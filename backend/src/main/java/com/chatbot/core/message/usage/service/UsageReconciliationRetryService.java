package com.chatbot.core.message.usage.service;

import com.chatbot.core.message.usage.model.UsageReconciliationDeadLetter;
import com.chatbot.core.message.usage.repository.UsageReconciliationDeadLetterRepository;
import com.chatbot.shared.utils.DateUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsageReconciliationRetryService {

    private static final int MAX_ATTEMPTS = 5;
    private static final long[] BACKOFF_MINUTES = {1, 5, 15, 60, 360};

    private final UsageReconciliationDeadLetterRepository deadLetterRepository;
    private final UsageBillingService usageBillingService;

    @Scheduled(cron = "${usage.billing.aggregate-cron:0 15 1 * * *}")
    @SchedulerLock(name = "UsageReconciliationRetryService_daily",
            lockAtMostFor = "30m", lockAtLeastFor = "5m")
    @Transactional(transactionManager = "messageTransactionManager")
    public void reconcileYesterday() {
        LocalDate period = LocalDate.now().minusDays(1);
        try {
            usageBillingService.aggregateDay(period);
        } catch (Exception e) {
            recordFailure(period, null, null, e);
        }
    }

    @Scheduled(fixedDelay = 120_000)
    @SchedulerLock(name = "UsageReconciliationRetryService_retry",
            lockAtMostFor = "5m", lockAtLeastFor = "1m")
    @Transactional(transactionManager = "messageTransactionManager")
    public void retryPending() {
        LocalDateTime now = DateUtils.nowUtcLocalDateTime();
        List<UsageReconciliationDeadLetter> due =
                deadLetterRepository.findByStatusInAndNextRetryAtBefore(
                        List.of(UsageReconciliationDeadLetter.Status.PENDING,
                                UsageReconciliationDeadLetter.Status.RETRYING),
                        now);
        for (UsageReconciliationDeadLetter deadLetter : due) {
            process(deadLetter);
        }
    }

    @Transactional(transactionManager = "messageTransactionManager")
    public void recordFailure(LocalDate period, String eventType,
                              Long tenantId, Exception error) {
        UsageReconciliationDeadLetter deadLetter =
                UsageReconciliationDeadLetter.builder()
                        .id(UUID.randomUUID())
                        .tenantId(tenantId)
                        .periodStart(period)
                        .eventType(eventType)
                        .attempts(0)
                        .nextRetryAt(DateUtils.nowUtcLocalDateTime().plusMinutes(1))
                        .status(UsageReconciliationDeadLetter.Status.PENDING)
                        .lastError(error.getMessage())
                        .build();
        deadLetterRepository.save(deadLetter);
    }

    private void process(UsageReconciliationDeadLetter deadLetter) {
        int attempt = deadLetter.getAttempts() + 1;
        deadLetter.setAttempts(attempt);
        deadLetter.setStatus(UsageReconciliationDeadLetter.Status.RETRYING);
        deadLetter.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        try {
            usageBillingService.aggregateDay(deadLetter.getPeriodStart());
            deadLetter.setStatus(UsageReconciliationDeadLetter.Status.PROCESSED);
            deadLetter.setLastError(null);
            deadLetter.setNextRetryAt(null);
            log.info("[UsageReconciliation] DLQ {} processed on attempt {}",
                    deadLetter.getId(), attempt);
        } catch (Exception e) {
            deadLetter.setLastError(e.getMessage());
            if (attempt >= MAX_ATTEMPTS) {
                deadLetter.setStatus(UsageReconciliationDeadLetter.Status.FAILED);
                deadLetter.setNextRetryAt(null);
                log.error("[UsageReconciliationDLQ] {} permanently failed after {} attempts",
                        deadLetter.getId(), attempt);
            } else {
                long backoff = BACKOFF_MINUTES[Math.min(attempt - 1,
                        BACKOFF_MINUTES.length - 1)];
                deadLetter.setStatus(UsageReconciliationDeadLetter.Status.PENDING);
                deadLetter.setNextRetryAt(DateUtils.nowUtcLocalDateTime()
                        .plusMinutes(backoff));
            }
        }
        deadLetterRepository.save(deadLetter);
    }
}
