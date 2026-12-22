package com.chatbot.core.payment.service;

import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.common.metrics.PaymentMetricsService;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.transaction.service.PaymentExpirationService;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PaymentExpirationServiceTest {

    @Test
    void expiryPublishesFailureEventOnlyAfterConditionalStatusUpdate() {
        SimplePaymentRepository paymentRepository = mock(SimplePaymentRepository.class);
        PaymentAuditService auditService = mock(PaymentAuditService.class);
        PaymentMetricsService metricsService = mock(PaymentMetricsService.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
        PaymentExpirationService service = new PaymentExpirationService(
            paymentRepository, auditService, metricsService, eventPublisher, transactionManager);
        SimplePayment payment = SimplePayment.builder()
            .referenceCode("REF-EXPIRED")
            .userId(10L)
            .tenantId(20L)
            .amount(new BigDecimal("10000"))
            .currency("VND")
            .status(PaymentStatus.PENDING)
            .expiresAt(LocalDateTime.now().minusMinutes(1))
            .build();
        when(paymentRepository.expirePendingPayment(
            eq("REF-EXPIRED"), eq(PaymentStatus.PENDING), eq(PaymentStatus.EXPIRED), any()))
            .thenReturn(1);

        service.expirePayment(payment);

        assertEquals(PaymentStatus.EXPIRED, payment.getStatus());
        verify(eventPublisher).publishEvent(any());
    }

    @Test
    void expiryDoesNotPublishWhenPaymentWasAlreadyChanged() {
        SimplePaymentRepository paymentRepository = mock(SimplePaymentRepository.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        PaymentExpirationService service = new PaymentExpirationService(
            paymentRepository, mock(PaymentAuditService.class), mock(PaymentMetricsService.class),
            eventPublisher, mock(PlatformTransactionManager.class));
        SimplePayment payment = SimplePayment.builder()
            .referenceCode("REF-CHANGED")
            .status(PaymentStatus.PENDING)
            .expiresAt(LocalDateTime.now().minusMinutes(1))
            .build();
        when(paymentRepository.expirePendingPayment(
            eq("REF-CHANGED"), eq(PaymentStatus.PENDING), eq(PaymentStatus.EXPIRED), any()))
            .thenReturn(0);

        service.expirePayment(payment);

        verify(paymentRepository, never()).save(any(SimplePayment.class));
        verify(eventPublisher, never()).publishEvent(any());
    }
}
