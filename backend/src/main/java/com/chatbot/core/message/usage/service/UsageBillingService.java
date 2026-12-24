package com.chatbot.core.message.usage.service;

import com.chatbot.core.message.usage.model.UsageDailyAggregate;
import com.chatbot.core.message.usage.model.UsageEvent;
import com.chatbot.core.message.usage.repository.UsageDailyAggregateRepository;
import com.chatbot.core.message.usage.repository.UsageEventRepository;
import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.tenant.service.TenantPackageService;
import com.chatbot.shared.utils.DateUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsageBillingService {

    public static final String EVENT_MESSAGE = "MESSAGE";
    public static final String EVENT_AI_TOKEN = "AI_TOKEN";

    private final UsageEventRepository eventRepository;
    private final UsageDailyAggregateRepository aggregateRepository;
    private final TenantPackageService tenantPackageService;

    @Transactional(transactionManager = "messageTransactionManager")
    public boolean recordEvent(Long tenantId, Long conversationId, String eventType,
                               long units, String idempotencyKey, String metadata) {
        if (tenantId == null || eventType == null || eventType.isBlank()
                || idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("tenant, event type and idempotency key are required");
        }
        if (units < 0) {
            throw new IllegalArgumentException("usage units must not be negative");
        }
        if (eventRepository.existsByTenantIdAndIdempotencyKey(tenantId, idempotencyKey)) {
            return false;
        }
        eventRepository.save(UsageEvent.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .conversationId(conversationId)
                .eventType(eventType)
                .units(units)
                .idempotencyKey(idempotencyKey)
                .occurredAt(DateUtils.nowUtcLocalDateTime())
                .metadata(metadata)
                .build());
        return true;
    }

    @Transactional(transactionManager = "messageTransactionManager", readOnly = true)
    public UsageSummary getSummary(Long tenantId, LocalDate from, LocalDate to) {
        if (tenantId == null) throw new IllegalArgumentException("tenantId is required");
        LocalDate start = from != null ? from : LocalDate.now().minusDays(29);
        LocalDate end = to != null ? to : LocalDate.now();
        if (end.isBefore(start)) throw new IllegalArgumentException("from must not be after to");

        LocalDateTime fromTime = start.atStartOfDay();
        LocalDateTime toTime = end.plusDays(1).atStartOfDay();
        long messages = eventRepository.sumUnits(tenantId, EVENT_MESSAGE, fromTime, toTime);
        long aiTokens = eventRepository.sumUnits(tenantId, EVENT_AI_TOKEN, fromTime, toTime);

        Package pkg = tenantPackageService.getCurrentTenantPackage(tenantId);
        Integer messageLimit = pkg != null ? pkg.getMessageLimit() : 0;
        Integer aiTokenLimit = pkg != null && pkg.getAiTokenLimit() != null
                ? pkg.getAiTokenLimit() : -1;

        return new UsageSummary(tenantId, start, end,
                aggregateRepository.findByTenantIdAndPeriodStartBetweenOrderByPeriodStartDesc(
                        tenantId, start, end),
                messages, aiTokens, messageLimit, aiTokenLimit);
    }

    public boolean canUseAiTokens(Long tenantId, long estimatedTokens) {
        if (tenantId == null) return false;
        Package pkg = tenantPackageService.getCurrentTenantPackage(tenantId);
        Integer limit = pkg != null ? pkg.getAiTokenLimit() : null;
        if (limit == null || limit < 0) return true;

        LocalDateTime now = DateUtils.nowUtcLocalDateTime();
        LocalDateTime from = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        long used = eventRepository.sumUnits(tenantId, EVENT_AI_TOKEN, from, now);
        return used + Math.max(0, estimatedTokens) <= limit;
    }

    @Transactional(transactionManager = "messageTransactionManager")
    public void aggregateDay(LocalDate date) {
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime to = date.plusDays(1).atStartOfDay();

        List<Long> tenants = eventRepository.findTenantIds(from, to);
        for (Long tenantId : tenants) {
            for (String eventType : eventRepository.findEventTypes(tenantId, from, to)) {
                long units = eventRepository.sumUnits(tenantId, eventType, from, to);
                long count = eventRepository.countUnits(tenantId, eventType, from, to);
                aggregateRepository.save(UsageDailyAggregate.builder()
                        .tenantId(tenantId)
                        .periodStart(date)
                        .eventType(eventType)
                        .units(units)
                        .eventCount(count)
                        .updatedAt(DateUtils.nowUtcLocalDateTime())
                        .build());
            }
        }
    }

    public record UsageSummary(
            Long tenantId,
            LocalDate from,
            LocalDate to,
            List<UsageDailyAggregate> daily,
            long messageUnits,
            long aiTokenUnits,
            Integer messageLimit,
            Integer aiTokenLimit
    ) {}
}
