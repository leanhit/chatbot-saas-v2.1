package com.chatbot.core.payment.transaction.service;

import com.chatbot.core.payment.transaction.model.PaymentRefundOutbox;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentRefundOutboxProcessor {

    private final PaymentRefundService refundService;
    private final BalanceService balanceService;

    @Scheduled(fixedDelayString = "${simplepayment.refund.outbox-poll-ms:5000}")
    @SchedulerLock(
        name = "PaymentRefundOutbox_dispatch",
        lockAtMostFor = "10m",
        lockAtLeastFor = "1s")
    public void dispatchPendingRefunds() {
        for (UUID id : refundService.findDueRefundIds()) {
            processRefund(id);
        }
    }

    private void processRefund(UUID id) {
        try {
            PaymentRefundOutbox request = refundService.getRefundRequest(id);
            balanceService.deductUserBalance(
                request.getUserId(), request.getAmount(), request.getPaymentReferenceCode());
            refundService.completeRefund(id);
        } catch (Exception failure) {
            try {
                refundService.recordRefundFailure(id, failure);
            } catch (Exception persistenceFailure) {
                log.error("Failed to persist retry state for refund outbox {}", id, persistenceFailure);
            }
        }
    }
}
