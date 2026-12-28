package com.chatbot.core.customer.controller;

import com.chatbot.core.customer.dto.ImportResultResponse;
import com.chatbot.core.customer.service.CustomerImportService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Import/export khách hàng hàng loạt (Epic 2.6).
 * Chỉ OWNER/EDITOR của tenant được import (bulk mutation).
 */
@RestController
@RequestMapping("/api/customer/import")
@RequiredArgsConstructor
@Slf4j
public class CustomerImportController {

    private final CustomerImportService customerImportService;
    private final TenantPermissionValidator permissionValidator;

    private String requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owners and editors can import customers");
        }
        return email;
    }

    /** Dry-run: parse + validate file, trả về lỗi từng dòng, không ghi DB. */
    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<ImportResultResponse>> preview(
            @RequestParam("file") MultipartFile file) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        return ResponseEntity.ok(ApiResponse.success(
                customerImportService.preview(file, tenantId)));
    }

    /** Import thật — all-or-nothing: có bất kỳ row lỗi nào thì không ghi gì. */
    @PostMapping("/execute")
    public ResponseEntity<ApiResponse<ImportResultResponse>> execute(
            @RequestParam("file") MultipartFile file) {
        String actor = requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        return ResponseEntity.ok(ApiResponse.success(
                customerImportService.importCustomers(file, tenantId, actor)));
    }
}
