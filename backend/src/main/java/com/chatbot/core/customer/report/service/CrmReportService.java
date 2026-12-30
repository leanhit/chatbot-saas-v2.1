package com.chatbot.core.customer.report.service;

import com.chatbot.core.customer.model.CustomerPipelineStage;
import com.chatbot.core.customer.report.dto.AgentWorkloadItem;
import com.chatbot.core.customer.report.dto.CrmOverviewResponse;
import com.chatbot.core.customer.report.dto.LeadConversionResponse;
import com.chatbot.core.customer.report.dto.ResponseTimesResponse;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.message.store.repository.ConversationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * CRM report (Epic 2.5) — tenant-scoped aggregates.
 * Period: from/to là LocalDate (inclusive), validate from <= to và range <= 366 ngày.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CrmReportService {

    private static final int MAX_RANGE_DAYS = 366;
    private static final int CSV_ROW_LIMIT = 10_000;

    private final ConversationRepository conversationRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final AgentRepository agentRepository;

    // ---------- Period validation ----------

    public record Period(LocalDate from, LocalDate to,
                         LocalDateTime fromDt, LocalDateTime toDt) {}

    public Period validatePeriod(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("from và to là bắt buộc (ISO date, vd 2026-01-01)");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("from phải <= to");
        }
        if (from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw new IllegalArgumentException("Khoảng thời gian tối đa " + MAX_RANGE_DAYS + " ngày");
        }
        return new Period(from, to, from.atStartOfDay(), to.atTime(23, 59, 59));
    }

    // ---------- Overview ----------

    @Transactional(value = "appTransactionManager", readOnly = true)
    public CrmOverviewResponse overview(Long tenantId, Period p) {
        long total = conversationRepository.countInRange(tenantId, p.fromDt(), p.toDt());
        return new CrmOverviewResponse(
                p.from(), p.to(), total,
                toMap(conversationRepository.countByChannelInRange(tenantId, p.fromDt(), p.toDt())),
                toMap(conversationRepository.countByStatusInRange(tenantId, p.fromDt(), p.toDt())),
                toMap(conversationRepository.countByResolutionStatusInRange(tenantId, p.fromDt(), p.toDt())));
    }

    // ---------- Lead conversion ----------

    @Transactional(value = "appTransactionManager", readOnly = true)
    public LeadConversionResponse leadConversion(Long tenantId, Period p) {
        List<Object[]> rows = customerProfileRepository.countByPipelineStage(tenantId);
        // Đếm theo stage name
        Map<String, Long> counts = new HashMap<>();
        long total = 0;
        for (Object[] row : rows) {
            String stage = row[0] != null ? row[0].toString() : "UNKNOWN";
            long c = ((Number) row[1]).longValue();
            counts.put(stage, c);
            total += c;
        }
        // Đảm bảo đủ các stage
        for (CustomerPipelineStage s : CustomerPipelineStage.values()) {
            counts.putIfAbsent(s.name(), 0L);
        }
        double wonRate = total > 0 ? counts.getOrDefault("WON", 0L) * 100.0 / total : 0.0;
        double qualifiedRate = total > 0
                ? (counts.getOrDefault("QUALIFIED", 0L) + counts.getOrDefault("NEGOTIATION", 0L)
                   + counts.getOrDefault("WON", 0L)) * 100.0 / total
                : 0.0;
        return new LeadConversionResponse(total, counts, wonRate, qualifiedRate);
    }

    // ---------- Response times ----------

    @Transactional(value = "appTransactionManager", readOnly = true)
    public ResponseTimesResponse responseTimes(Long tenantId, Period p) {
        return new ResponseTimesResponse(
                conversationRepository.avgFirstAgentResponseSecondsInRange(tenantId, p.fromDt(), p.toDt()),
                conversationRepository.avgFirstBotResponseSecondsInRange(tenantId, p.fromDt(), p.toDt()),
                conversationRepository.avgResolutionSecondsInRange(tenantId, p.fromDt(), p.toDt()),
                conversationRepository.countResolvedInRange(tenantId, p.fromDt(), p.toDt()));
    }

    // ---------- Agent workload / leaderboard ----------

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<AgentWorkloadItem> agentWorkload(Long tenantId, Period p) {
        Map<Long, String> agentNames = agentRepository.findByTenantId(tenantId).stream()
                .collect(Collectors.toMap(Agent::getId, Agent::getName, (a, b) -> a));

        return conversationRepository.agentWorkloadInRange(tenantId, p.fromDt(), p.toDt()).stream()
                .map(row -> {
                    Long agentId = ((Number) row[0]).longValue();
                    long total = ((Number) row[1]).longValue();
                    long resolved = ((Number) row[2]).longValue();
                    Double avgResp = row[3] != null ? ((Number) row[3]).doubleValue() : null;
                    long open = ((Number) row[4]).longValue();
                    double rate = total > 0 ? resolved * 100.0 / total : 0.0;
                    return new AgentWorkloadItem(agentId, agentNames.getOrDefault(agentId, "Agent " + agentId),
                            total, resolved, rate, avgResp, open);
                })
                .sorted((a, b) -> Long.compare(b.resolvedCount(), a.resolvedCount()))
                .collect(Collectors.toList());
    }

    // ---------- CSV export ----------

    /**
     * Export conversations ra CSV. Sync, giới hạn {@value #CSV_ROW_LIMIT} dòng
     * (async export cho volume lớn để phase sau nếu cần).
     */
    @Transactional(value = "appTransactionManager", readOnly = true)
    public String exportConversationsCsv(Long tenantId, Period p) {
        List<Conversation> rows = conversationRepository.findForCrmReport(tenantId, p.fromDt(), p.toDt());
        boolean truncated = rows.size() > CSV_ROW_LIMIT;
        if (truncated) {
            rows = rows.subList(0, CSV_ROW_LIMIT);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("id,created_at,channel,status,resolution_status,agent_assigned_id,external_user_id,user_name\n");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (Conversation c : rows) {
            sb.append(c.getId()).append(',')
              .append(c.getCreatedAt() != null ? c.getCreatedAt().format(fmt) : "").append(',')
              .append(csv(c.getChannel() != null ? c.getChannel().name() : "")).append(',')
              .append(csv(c.getStatus() != null ? c.getStatus().getValue() : "")).append(',')
              .append(csv(c.getResolutionStatus())).append(',')
              .append(c.getAgentAssignedId() != null ? c.getAgentAssignedId() : "").append(',')
              .append(csv(c.getExternalUserId())).append(',')
              .append(csv(c.getUserName())).append('\n');
        }
        if (truncated) {
            sb.append("# TRUNCATED at ").append(CSV_ROW_LIMIT).append(" rows\n");
        }
        return sb.toString();
    }

    private String csv(String v) {
        if (v == null) return "";
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return '"' + v.replace("\"", "\"\"") + '"';
        }
        return v;
    }

    private Map<String, Long> toMap(List<Object[]> rows) {
        Map<String, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put(row[0] != null ? row[0].toString() : "UNKNOWN",
                    row[1] != null ? ((Number) row[1]).longValue() : 0L);
        }
        return map;
    }
}
