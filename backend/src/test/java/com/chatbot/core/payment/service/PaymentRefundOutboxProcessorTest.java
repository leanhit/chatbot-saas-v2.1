package com.chatbot.core.payment.service;

import com.chatbot.core.payment.transaction.model.PaymentRefundOutbox;
import com.chatbot.core.payment.transaction.service.BalanceService;
import com.chatbot.core.payment.transaction.service.PaymentRefundOutboxProcessor;
import com.chatbot.core.payment.transaction.service.PaymentRefundService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentRefundOutboxProcessorTest {
    private PaymentRefundService refundService;
    private BalanceService balanceService;
    private PaymentRefundOutboxProcessor processor;

    @BeforeEach
    void setUp() {
        refundService = mock(PaymentRefundService.class);
        balanceService = mock(BalanceService.class);
        processor = new PaymentRefundOutboxProcessor(refundService, balanceService);
    }

    @Test
    void successfulLedgerDebitCompletesTheRefund() {
        UUID id = UUID.randomUUID();
        PaymentRefundOutbox request = PaymentRefundOutbox.builder()
            .id(id)
            .paymentReferenceCode("PAY-1")
            .userId(3L)
            .amount(new BigDecimal("250"))
            .build();
        when(refundService.findDueRefundIds()).thenReturn(List.of(id));
        when(refundService.getRefundRequest(id)).thenReturn(request);

        processor.dispatchPendingRefunds();

        verify(balanceService).deductUserBalance(3L, new BigDecimal("250"), "PAY-1");
        verify(refundService).completeRefund(id);
        verify(refundService, never()).recordRefundFailure(
            org.mockito.ArgumentMatchers.eq(id), org.mockito.ArgumentMatchers.any(Exception.class));
    }

    @Test
    void ledgerFailureIsRecordedForRetry() {
        UUID id = UUID.randomUUID();
        PaymentRefundOutbox request = PaymentRefundOutbox.builder()
            .id(id)
            .paymentReferenceCode("PAY-1")
            .userId(3L)
            .amount(new BigDecimal("250"))
            .build();
        IllegalStateException failure = new IllegalStateException("ledger unavailable");
        when(refundService.findDueRefundIds()).thenReturn(List.of(id));
        when(refundService.getRefundRequest(id)).thenReturn(request);
        doThrow(failure).when(balanceService)
            .deductUserBalance(3L, new BigDecimal("250"), "PAY-1");

        processor.dispatchPendingRefunds();

        verify(refundService).recordRefundFailure(id, failure);
        verify(refundService, never()).completeRefund(id);
    }
}
