package com.chatbot.core.payment.service;

import com.chatbot.core.payment.common.audit.PaymentAuditLog.AuditAction;
import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.common.event.PaymentRefundedEvent;
import com.chatbot.core.payment.common.metrics.PaymentMetricsService;
import com.chatbot.core.payment.invoice.model.Invoice;
import com.chatbot.core.payment.transaction.model.PaymentRefundOutbox;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.repository.PaymentRefundOutboxRepository;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.transaction.service.PaymentRefundService;
import com.chatbot.core.payment.transaction.port.RefundInvoiceUpdater;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentRefundServiceTest {
    private SimplePaymentRepository paymentRepository;
    private PaymentRefundOutboxRepository refundOutboxRepository;
    private PaymentAuditService auditService;
    private PaymentMetricsService metricsService;
    private RefundInvoiceUpdater refundInvoiceUpdater;
    private ApplicationEventPublisher eventPublisher;
    private PaymentRefundService refundService;
    private SimplePayment payment;
    private Invoice invoice;

    @BeforeEach
    void setUp() {
        paymentRepository = mock(SimplePaymentRepository.class);
        refundOutboxRepository = mock(PaymentRefundOutboxRepository.class);
        auditService = mock(PaymentAuditService.class);
        metricsService = mock(PaymentMetricsService.class);
        refundInvoiceUpdater = mock(RefundInvoiceUpdater.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        refundService = new PaymentRefundService(
            paymentRepository,
            refundOutboxRepository,
            auditService,
            metricsService,
            refundInvoiceUpdater,
            eventPublisher
        );

        payment = SimplePayment.builder()
            .referenceCode("PAY-1")
            .userId(3L)
            .tenantId(4L)
            .amount(new BigDecimal("250"))
            .currency("VND")
            .status(PaymentStatus.COMPLETED)
            .build();
        invoice = Invoice.builder()
            .paymentReference("PAY-1")
            .tenantId(4L)
            .status(Invoice.InvoiceStatus.PAID)
            .build();
        when(paymentRepository.findByReferenceCodeWithLock("PAY-1"))
            .thenReturn(Optional.of(payment));
        when(paymentRepository.save(payment)).thenAnswer(invocation -> invocation.getArgument(0));
        when(refundOutboxRepository.save(any(PaymentRefundOutbox.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
        org.mockito.Mockito.doAnswer(invocation -> {
            invoice.setStatus(Invoice.InvoiceStatus.REFUNDED);
            return null;
        }).when(refundInvoiceUpdater).markRefunded("PAY-1", 4L);
    }

    @Test
    void refundRequestPersistsPendingStatusAndOutboxWithoutChangingBalanceOrInvoice() {
        SimplePayment pending = refundService.refundPayment("PAY-1", "duplicate charge", 99L);

        assertEquals(PaymentStatus.REFUND_PENDING, pending.getStatus());
        ArgumentCaptor<PaymentRefundOutbox> outboxCaptor =
            ArgumentCaptor.forClass(PaymentRefundOutbox.class);
        verify(refundOutboxRepository).save(outboxCaptor.capture());
        assertEquals("PAY-1", outboxCaptor.getValue().getPaymentReferenceCode());
        assertEquals(3L, outboxCaptor.getValue().getUserId());
        assertEquals(new BigDecimal("250"), outboxCaptor.getValue().getAmount());
        assertEquals("PENDING", outboxCaptor.getValue().getStatus());
        assertEquals("duplicate charge", outboxCaptor.getValue().getReason());
        verify(auditService).logPaymentAction(
            eq("PAY-1"), eq(3L), eq(4L), eq(AuditAction.PAYMENT_REFUND_REQUESTED),
            eq("COMPLETED"), eq("REFUND_PENDING"), eq(new BigDecimal("250")),
            any(String.class), isNull());
        verify(refundInvoiceUpdater, never()).markRefunded("PAY-1", 4L);
        verify(eventPublisher, never()).publishEvent(any(PaymentRefundedEvent.class));
        verify(metricsService, never()).incrementPaymentRefunded();
    }

    @Test
    void repeatedPendingRequestIsIdempotent() {
        refundService.refundPayment("PAY-1", "duplicate charge", 99L);
        PaymentRefundOutbox existing = PaymentRefundOutbox.builder()
            .id(UUID.randomUUID())
            .paymentReferenceCode("PAY-1")
            .userId(3L)
            .tenantId(4L)
            .amount(new BigDecimal("250"))
            .reason("duplicate charge")
            .requestedBy(99L)
            .status("PENDING")
            .attempts(0)
            .build();
        payment.setStatus(PaymentStatus.REFUND_PENDING);
        when(refundOutboxRepository.findByPaymentReferenceCode("PAY-1"))
            .thenReturn(Optional.of(existing));

        SimplePayment stillPending = refundService.refundPayment("PAY-1", "retry", 99L);

        assertEquals(PaymentStatus.REFUND_PENDING, stillPending.getStatus());
        verify(refundOutboxRepository).save(any(PaymentRefundOutbox.class));
    }

    @Test
    void repeatedAdminRequestRequeuesRefundAfterAutomaticRetriesWereExhausted() {
        payment.setStatus(PaymentStatus.REFUND_PENDING);
        PaymentRefundOutbox failed = PaymentRefundOutbox.builder()
            .id(UUID.randomUUID())
            .paymentReferenceCode("PAY-1")
            .userId(3L)
            .tenantId(4L)
            .amount(new BigDecimal("250"))
            .reason("duplicate charge")
            .requestedBy(99L)
            .status("FAILED")
            .attempts(10)
            .lastError("temporary outage")
            .build();
        when(refundOutboxRepository.findByPaymentReferenceCode("PAY-1"))
            .thenReturn(Optional.of(failed));

        refundService.refundPayment("PAY-1", "retry", 99L);

        assertEquals("PENDING", failed.getStatus());
        assertEquals(0, failed.getAttempts());
        assertNotNull(failed.getNextAttemptAt());
        assertNull(failed.getLastError());
        assertNull(failed.getProcessedAt());
    }

    @Test
    void completingRefundFinalizesPaymentInvoiceAndPublishesRefundEvent() {
        UUID outboxId = UUID.randomUUID();
        PaymentRefundOutbox outbox = PaymentRefundOutbox.builder()
            .id(outboxId)
            .paymentReferenceCode("PAY-1")
            .userId(3L)
            .tenantId(4L)
            .amount(new BigDecimal("250"))
            .reason("duplicate charge")
            .requestedBy(99L)
            .status("PENDING")
            .attempts(0)
            .build();
        payment.setStatus(PaymentStatus.REFUND_PENDING);
        when(refundOutboxRepository.findByIdWithLock(outboxId)).thenReturn(Optional.of(outbox));

        refundService.completeRefund(outboxId);

        assertEquals(PaymentStatus.REFUNDED, payment.getStatus());
        assertEquals(Invoice.InvoiceStatus.REFUNDED, invoice.getStatus());
        assertEquals("COMPLETED", outbox.getStatus());
        verify(eventPublisher).publishEvent(any(PaymentRefundedEvent.class));
        verify(refundInvoiceUpdater).markRefunded("PAY-1", 4L);
    }

    @Test
    void failedRefundAttemptIsPersistedForAutomaticRetry() {
        UUID outboxId = UUID.randomUUID();
        PaymentRefundOutbox outbox = PaymentRefundOutbox.builder()
            .id(outboxId)
            .paymentReferenceCode("PAY-1")
            .userId(3L)
            .tenantId(4L)
            .amount(new BigDecimal("250"))
            .reason("duplicate charge")
            .requestedBy(99L)
            .status("PENDING")
            .attempts(0)
            .build();
        when(refundOutboxRepository.findByIdWithLock(outboxId)).thenReturn(Optional.of(outbox));

        refundService.recordRefundFailure(outboxId, new IllegalStateException("temporary outage"));

        assertEquals("PENDING", outbox.getStatus());
        assertEquals(1, outbox.getAttempts());
        assertEquals("temporary outage", outbox.getLastError());
        assertNotNull(outbox.getNextAttemptAt());
        assertTrue(outbox.getNextAttemptAt().isAfter(outbox.getCreatedAt()));
    }

    @Test
    void refundRequestRejectsNonCompletedPayments() {
        payment.setStatus(PaymentStatus.REFUNDED);

        assertThrows(IllegalStateException.class, () ->
            refundService.refundPayment("PAY-1", "duplicate charge", 99L));

        verify(refundOutboxRepository, never()).save(any(PaymentRefundOutbox.class));
    }
}
