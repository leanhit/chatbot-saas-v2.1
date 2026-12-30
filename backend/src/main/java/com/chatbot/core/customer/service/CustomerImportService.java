package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.ImportResultResponse;
import com.chatbot.core.customer.dto.ImportRowError;
import com.chatbot.core.customer.model.CustomerPipelineStage;
import com.chatbot.core.customer.model.CustomerProfile;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import com.chatbot.shared.utils.DateUtils;

/**
 * Import khách hàng từ CSV/XLSX (Epic 2.6).
 * - Header allowlist, reject unknown column
 * - Validate toàn bộ trước khi mutate (all-or-nothing khi có lỗi)
 * - Size limit: file ≤ 5MB, rows ≤ 5000
 * - Tenant isolated: mọi profile tạo đều gắn tenantId hiện tại
 * - Audit log số imported/skipped/failed
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerImportService {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_ROWS = 5000;
    private static final int MAX_ERRORS_RETURNED = 100;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    /** Header allowlist: normalized (lowercase, no separators) → canonical field */
    private static final Map<String, String> HEADER_ALLOWLIST = Map.ofEntries(
            Map.entry("externalid", "externalId"),
            Map.entry("external_id", "externalId"),
            Map.entry("name", "name"),
            Map.entry("email", "email"),
            Map.entry("phone", "phone"),
            Map.entry("avatarurl", "avatarUrl"),
            Map.entry("avatar_url", "avatarUrl"),
            Map.entry("status", "status"),
            Map.entry("tier", "tier"),
            Map.entry("preferredlanguage", "preferredLanguage"),
            Map.entry("preferred_language", "preferredLanguage"),
            Map.entry("timezone", "timezone"),
            Map.entry("pipelinestage", "pipelineStage"),
            Map.entry("pipeline_stage", "pipelineStage")
    );

    private final CustomerProfileRepository customerProfileRepository;
    private final TenantAuditLogService auditLogService;

    private record ParsedSheet(List<String> headers, List<Map<String, String>> rows) {}

    // ---------- Public API ----------

    /** Dry-run: parse + validate, không ghi DB. */
    public ImportResultResponse preview(MultipartFile file, Long tenantId) {
        ParsedSheet sheet = parseAndValidateFile(file);
        ValidationOutcome outcome = validateRows(sheet, tenantId);
        return buildResult(true, sheet.rows().size(), outcome);
    }

    /**
     * Import thật. Validate toàn bộ trước; nếu có bất kỳ row error nào →
     * KHÔNG mutate gì cả (all-or-nothing), trả về danh sách lỗi.
     */
    @Transactional("appTransactionManager")
    public ImportResultResponse importCustomers(MultipartFile file, Long tenantId, String actorEmail) {
        ParsedSheet sheet = parseAndValidateFile(file);
        ValidationOutcome outcome = validateRows(sheet, tenantId);

        if (!outcome.errors().isEmpty()) {
            return buildResult(false, sheet.rows().size(), outcome);
        }

        int imported = 0;
        int skipped = 0;
        Set<String> seenInFile = new HashSet<>();
        LocalDateTime now = DateUtils.nowUtcLocalDateTime();

        for (Map<String, String> row : sheet.rows()) {
            String externalId = row.get("externalId").trim();
            if (seenInFile.contains(externalId)
                    || customerProfileRepository.existsByExternalIdAndTenantId(externalId, tenantId)) {
                skipped++;
                continue;
            }
            seenInFile.add(externalId);

            CustomerProfile profile = CustomerProfile.builder()
                    .externalId(externalId)
                    .name(row.get("name").trim())
                    .email(blankToNull(row.get("email")))
                    .phone(blankToNull(row.get("phone")))
                    .avatarUrl(blankToNull(row.get("avatarUrl")))
                    .status(parseEnum(row.get("status"), CustomerProfile.CustomerStatus.class,
                            CustomerProfile.CustomerStatus.ACTIVE))
                    .tier(parseEnum(row.get("tier"), CustomerProfile.CustomerTier.class,
                            CustomerProfile.CustomerTier.FREE))
                    .pipelineStage(parseEnum(row.get("pipelineStage"), CustomerPipelineStage.class,
                            CustomerPipelineStage.NEW))
                    .preferredLanguage(blankToNull(row.get("preferredLanguage")))
                    .timezone(blankToNull(row.get("timezone")))
                    .firstContactAt(now)
                    .lastContactAt(now)
                    .totalConversations(0)
                    .totalMessages(0)
                    .isBlocked(false)
                    .build();
            profile.setTenantId(tenantId);
            customerProfileRepository.save(profile);
            imported++;
        }

        auditLogService.logActionAsync(tenantId, actorEmail, "CUSTOMER_IMPORT",
                "file=" + file.getOriginalFilename()
                        + ", total=" + sheet.rows().size()
                        + ", imported=" + imported
                        + ", skipped=" + skipped
                        + ", failed=" + outcome.errors().size());
        log.info("Customer import done tenant={} file={} imported={} skipped={}",
                tenantId, file.getOriginalFilename(), imported, skipped);

        return new ImportResultResponse(false, sheet.rows().size(),
                sheet.rows().size() - skipped, imported, skipped, 0, List.of());
    }

    // ---------- Parse ----------

    private ParsedSheet parseAndValidateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File trống");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("File vượt quá giới hạn 5MB");
        }
        String name = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase(Locale.ROOT) : "";
        try {
            if (name.endsWith(".csv")) {
                return parseCsv(file);
            } else if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
                return parseExcel(file);
            }
            throw new IllegalArgumentException("Chỉ hỗ trợ file .csv, .xlsx, .xls");
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("Parse import file failed: {}", e.getMessage(), e);
            throw new IllegalArgumentException("Không đọc được file: " + e.getMessage());
        }
    }

    private ParsedSheet parseCsv(MultipartFile file) throws Exception {
        List<List<String>> table = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    table.add(parseCsvLine(line));
                }
            }
        }
        return toSheet(table);
    }

    /** CSV line parser hỗ trợ dấu phẩy trong ngoặc kép. */
    private List<String> parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cur.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString().trim());
        return out;
    }

    private ParsedSheet parseExcel(MultipartFile file) throws Exception {
        List<List<String>> table = new ArrayList<>();
        try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            for (Row row : sheet) {
                List<String> cells = new ArrayList<>();
                for (int i = 0; i < row.getLastCellNum(); i++) {
                    cells.add(cellToString(row.getCell(i)));
                }
                if (cells.stream().anyMatch(s -> !s.isBlank())) {
                    table.add(cells);
                }
            }
        }
        return toSheet(table);
    }

    private String cellToString(Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> {
                double v = cell.getNumericCellValue();
                yield v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                try { yield cell.getStringCellValue().trim(); }
                catch (Exception e) { yield String.valueOf(cell.getNumericCellValue()); }
            }
            default -> "";
        };
    }

    private ParsedSheet toSheet(List<List<String>> table) {
        if (table.isEmpty()) {
            throw new IllegalArgumentException("File không có dữ liệu");
        }
        List<String> rawHeaders = table.get(0);
        List<String> canonicalHeaders = new ArrayList<>();
        List<String> unknownHeaders = new ArrayList<>();
        for (String h : rawHeaders) {
            String key = normalizeHeader(h);
            String canonical = HEADER_ALLOWLIST.get(key);
            if (canonical == null) {
                unknownHeaders.add(h);
                canonicalHeaders.add(null);
            } else {
                canonicalHeaders.add(canonical);
            }
        }
        if (!unknownHeaders.isEmpty()) {
            throw new IllegalArgumentException(
                    "Header không hợp lệ (không nằm trong allowlist): " + String.join(", ", unknownHeaders));
        }
        if (!canonicalHeaders.contains("externalId") || !canonicalHeaders.contains("name")) {
            throw new IllegalArgumentException("File phải có ít nhất 2 cột: externalId và name");
        }

        List<Map<String, String>> rows = new ArrayList<>();
        for (int i = 1; i < table.size(); i++) {
            if (rows.size() >= MAX_ROWS) {
                throw new IllegalArgumentException("Vượt quá giới hạn " + MAX_ROWS + " dòng");
            }
            List<String> cells = table.get(i);
            Map<String, String> row = new HashMap<>();
            for (int c = 0; c < canonicalHeaders.size(); c++) {
                String field = canonicalHeaders.get(c);
                String value = c < cells.size() ? cells.get(c) : "";
                if (field != null) {
                    row.put(field, value);
                }
            }
            rows.add(row);
        }
        return new ParsedSheet(canonicalHeaders, rows);
    }

    private String normalizeHeader(String h) {
        if (h == null) return "";
        return h.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s\\-_]+", "");
    }

    // ---------- Validation ----------

    private record ValidationOutcome(List<ImportRowError> errors, Set<String> validExternalIds) {}

    private ValidationOutcome validateRows(ParsedSheet sheet, Long tenantId) {
        List<ImportRowError> errors = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Set<String> validExternalIds = new HashSet<>();

        for (int i = 0; i < sheet.rows().size(); i++) {
            int rowNum = i + 2; // header là dòng 1
            Map<String, String> row = sheet.rows().get(i);
            boolean rowOk = true;

            for (Map.Entry<String, String> entry : row.entrySet()) {
                String value = trim(entry.getValue());
                if (isSpreadsheetFormula(value)) {
                    errors.add(new ImportRowError(rowNum, entry.getKey(),
                            "Giá trị không được bắt đầu bằng ký hiệu công thức (=, +, -, @)"));
                    rowOk = false;
                }
            }

            String externalId = trim(row.get("externalId"));
            if (externalId.isEmpty()) {
                errors.add(new ImportRowError(rowNum, "externalId", "externalId là bắt buộc"));
                rowOk = false;
            } else if (seen.contains(externalId)) {
                errors.add(new ImportRowError(rowNum, "externalId", "externalId trùng trong file: " + externalId));
                rowOk = false;
            } else if (customerProfileRepository.existsByExternalIdAndTenantId(externalId, tenantId)) {
                // Trùng tenant → sẽ skip khi import, không phải error
            } else {
                seen.add(externalId);
            }

            if (trim(row.get("name")).isEmpty()) {
                errors.add(new ImportRowError(rowNum, "name", "name là bắt buộc"));
                rowOk = false;
            }

            String email = trim(row.get("email"));
            if (!email.isEmpty() && !EMAIL_PATTERN.matcher(email).matches()) {
                errors.add(new ImportRowError(rowNum, "email", "email không hợp lệ: " + email));
                rowOk = false;
            }

            String status = trim(row.get("status"));
            if (!status.isEmpty() && !isValidEnum(status, CustomerProfile.CustomerStatus.class)) {
                errors.add(new ImportRowError(rowNum, "status", "status không hợp lệ: " + status
                        + " (cho phép: ACTIVE, INACTIVE, BLOCKED, CHURNED)"));
                rowOk = false;
            }

            String tier = trim(row.get("tier"));
            if (!tier.isEmpty() && !isValidEnum(tier, CustomerProfile.CustomerTier.class)) {
                errors.add(new ImportRowError(rowNum, "tier", "tier không hợp lệ: " + tier
                        + " (cho phép: FREE, BASIC, PREMIUM, ENTERPRISE)"));
                rowOk = false;
            }

            String stage = trim(row.get("pipelineStage"));
            if (!stage.isEmpty() && !isValidEnum(stage, CustomerPipelineStage.class)) {
                errors.add(new ImportRowError(rowNum, "pipelineStage", "pipelineStage không hợp lệ: " + stage
                        + " (cho phép: NEW, CONTACTED, QUALIFIED, NEGOTIATION, WON, LOST)"));
                rowOk = false;
            }

            if (rowOk && !externalId.isEmpty()) {
                validExternalIds.add(externalId);
            }
            if (errors.size() >= MAX_ERRORS_RETURNED * 2) {
                errors.add(new ImportRowError(-1, "-", "... và nhiều lỗi khác (đã cắt bớt)"));
                break;
            }
        }
        return new ValidationOutcome(errors, validExternalIds);
    }

    private ImportResultResponse buildResult(boolean dryRun, int totalRows, ValidationOutcome outcome) {
        List<ImportRowError> capped = outcome.errors().size() > MAX_ERRORS_RETURNED
                ? outcome.errors().subList(0, MAX_ERRORS_RETURNED)
                : outcome.errors();
        int failed = outcome.errors().isEmpty() ? 0 : totalRows;
        return new ImportResultResponse(dryRun, totalRows,
                outcome.errors().isEmpty() ? totalRows : 0,
                0, 0, failed, capped);
    }

    // ---------- Helpers ----------

    private String trim(String v) {
        return v == null ? "" : v.trim();
    }

    private boolean isSpreadsheetFormula(String v) {
        if (v == null || v.isBlank()) return false;
        char first = v.trim().charAt(0);
        return first == '=' || first == '+' || first == '-' || first == '@';
    }

    private String blankToNull(String v) {
        String t = trim(v);
        return t.isEmpty() ? null : t;
    }

    private <E extends Enum<E>> boolean isValidEnum(String value, Class<E> enumClass) {
        try {
            Enum.valueOf(enumClass, value.trim().toUpperCase(Locale.ROOT));
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private <E extends Enum<E>> E parseEnum(String value, Class<E> enumClass, E defaultValue) {
        String v = trim(value);
        if (v.isEmpty()) return defaultValue;
        try {
            return Enum.valueOf(enumClass, v.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return defaultValue;
        }
    }
}
