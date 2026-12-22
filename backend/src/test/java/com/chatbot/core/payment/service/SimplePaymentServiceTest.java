package com.chatbot.core.payment.service;

import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.common.metrics.PaymentMetricsService;
import com.chatbot.core.payment.gateway.service.QRCodeService;
import com.chatbot.core.payment.gateway.service.BankApiService;
import com.chatbot.core.payment.transaction.mapper.DepositMapper;
import com.chatbot.core.payment.plan.service.PackageValidationService;
import com.chatbot.core.payment.transaction.dto.DepositRequest;
import org.springframework.context.ApplicationEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class SimplePaymentServiceTest {

    @Mock
    private SimplePaymentRepository paymentRepository;
    @Mock private PaymentAuditService paymentAuditService;
    @Mock private PaymentMetricsService paymentMetricsService;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private QRCodeService qrCodeService;
    @Mock private BankApiService bankApiService;
    @Mock private DepositMapper depositMapper;
    @Mock private PackageValidationService packageValidationService;

    @InjectMocks
    private SimplePaymentService simplePaymentService;

    private SimplePayment testPayment;

    @BeforeEach
    void setUp() {
        testPayment = new SimplePayment();
        testPayment.setId(100L);
        testPayment.setReferenceCode("REF-123");
        testPayment.setAmount(BigDecimal.valueOf(100000));
        testPayment.setStatus(PaymentStatus.PENDING);
        testPayment.setUserId(1L);
        testPayment.setTenantId(1L);
    }

    @Test
    void getPaymentByReference_Success() {
        when(paymentRepository.findByReferenceCode("REF-123")).thenReturn(Optional.of(testPayment));

        SimplePayment payment = simplePaymentService.getPaymentByReference("REF-123");

        assertNotNull(payment);
        assertEquals("REF-123", payment.getReferenceCode());
    }

    @Test
    void getPaymentByReference_NotFound() {
        when(paymentRepository.findByReferenceCode("REF-999")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> {
            simplePaymentService.getPaymentByReference("REF-999");
        });
    }

    @Test
    void monthlyDepositUsageReportsThatNoCapIsEnforced() {
        when(paymentRepository.countByTenantIdAndCreatedAtAfterAndStatus(
            eq(1L), any(LocalDateTime.class), eq(PaymentStatus.COMPLETED))).thenReturn(2L);
        when(paymentRepository.sumAmountByTenantIdAndCreatedAtAfterAndStatus(
            eq(1L), any(LocalDateTime.class), eq(PaymentStatus.COMPLETED)))
            .thenReturn(new BigDecimal("125000"));

        var usage = simplePaymentService.getCurrentDepositLimits(7L, 1L);

        assertEquals(2L, usage.get("completedDepositsThisMonth"));
        assertEquals(new BigDecimal("125000"), usage.get("completedAmountThisMonth"));
        assertEquals(false, usage.get("monthlyLimitsEnforced"));
    }

    @Test
    void createDepositDoesNotPublishCompletionEvent() {
        when(paymentRepository.save(any(SimplePayment.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
        when(qrCodeService.generateQRCode(any(), any(), any())).thenReturn("qr-payload");

        simplePaymentService.createDeposit(
            DepositRequest.builder().amount(new BigDecimal("50000")).build(),
            1L,
            1L
        );

        verify(eventPublisher, never()).publishEvent(any());
        ArgumentCaptor<SimplePayment> savedPayments = ArgumentCaptor.forClass(SimplePayment.class);
        verify(paymentRepository, times(2)).save(savedPayments.capture());
        assertEquals(PaymentStatus.PENDING, savedPayments.getAllValues().get(0).getStatus());
        verify(paymentMetricsService).incrementPaymentCreated();
        verify(depositMapper).toResponse(any(SimplePayment.class), eq("qr-payload"));
    }

    @Test
    void createDepositRejectsPackagePriceMismatchBeforeCreatingPayment() {
        when(packageValidationService.isValidPackage("pro")).thenReturn(true);
        when(packageValidationService.isPaymentAmountValid("pro", new BigDecimal("50000")))
            .thenReturn(false);

        assertThrows(IllegalArgumentException.class, () ->
            simplePaymentService.createDeposit(
                DepositRequest.builder()
                    .amount(new BigDecimal("50000"))
                    .targetPackageId("pro")
                    .build(),
                1L,
                1L
            ));

        verify(paymentRepository, never()).save(any(SimplePayment.class));
    }

    @Test
    void createDepositRejectsAmountsOutsideConfiguredRange() {
        assertThrows(IllegalArgumentException.class, () -> simplePaymentService.createDeposit(
            DepositRequest.builder().amount(new BigDecimal("9999")).build(), 1L, 1L));
        assertThrows(IllegalArgumentException.class, () -> simplePaymentService.createDeposit(
            DepositRequest.builder().amount(new BigDecimal("50000001")).build(), 1L, 1L));

        verify(paymentRepository, never()).save(any(SimplePayment.class));
    }

    @Test
    void createDepositAcceptsConfiguredAmountBoundaries() {
        when(paymentRepository.save(any(SimplePayment.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
        when(qrCodeService.generateQRCode(any(), any(), any())).thenReturn("qr-payload");

        simplePaymentService.createDeposit(
            DepositRequest.builder().amount(new BigDecimal("10000")).build(), 1L, 1L);
        simplePaymentService.createDeposit(
            DepositRequest.builder().amount(new BigDecimal("50000000")).build(), 1L, 1L);

        verify(paymentRepository, times(4)).save(any(SimplePayment.class));
    }

    @Test
    void createDepositRejectsUnsupportedCurrencyAndFractionalVnd() {
        assertThrows(IllegalArgumentException.class, () -> simplePaymentService.createDeposit(
            DepositRequest.builder().amount(new BigDecimal("50000")).currency("USD").build(), 1L, 1L));
        assertThrows(IllegalArgumentException.class, () -> simplePaymentService.createDeposit(
            DepositRequest.builder().amount(new BigDecimal("50000.50")).build(), 1L, 1L));

        verify(paymentRepository, never()).save(any(SimplePayment.class));
    }

    @Test
    void completePaymentPersistsExpirationWithoutPublishingCompletion() {
        testPayment.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(paymentRepository.findByReferenceCodeWithLock("REF-123"))
            .thenReturn(Optional.of(testPayment));

        boolean completed = simplePaymentService.completePayment("REF-123", "BANK-1");

        assertFalse(completed);
        assertEquals(PaymentStatus.EXPIRED, testPayment.getStatus());
        verify(paymentRepository).save(testPayment);
        verify(eventPublisher, never()).publishEvent(any());
        verify(paymentMetricsService, never()).incrementPaymentCompleted();
        verify(paymentMetricsService).incrementPaymentExpired();
    }

    @Test
    void completePaymentDoesNotCompleteTerminalPaymentStatuses() {
        for (PaymentStatus status : List.of(
                PaymentStatus.EXPIRED,
                PaymentStatus.CANCELLED,
                PaymentStatus.FAILED,
                PaymentStatus.COMPLETED)) {
            testPayment.setStatus(status);
            when(paymentRepository.findByReferenceCodeWithLock("REF-123"))
                .thenReturn(Optional.of(testPayment));

            assertFalse(simplePaymentService.completePayment("REF-123", "BANK-1"));
        }

        verify(paymentRepository, never()).save(any(SimplePayment.class));
        verify(eventPublisher, never()).publishEvent(any());
        verify(paymentAuditService, never()).logPaymentAction(
            any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(paymentMetricsService, never()).incrementPaymentCompleted();
    }

    @Test
    void completePaymentRejectsBankTransactionIdAlreadyUsedByAnotherPayment() {
        when(paymentRepository.findByReferenceCodeWithLock("REF-123"))
            .thenReturn(Optional.of(testPayment));
        when(paymentRepository.existsByBankTransactionId("BANK-USED")).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
            () -> simplePaymentService.completePayment("REF-123", "BANK-USED"));

        verify(paymentRepository, never()).save(any(SimplePayment.class));
        verify(eventPublisher, never()).publishEvent(any());
        verify(paymentMetricsService, never()).incrementPaymentCompleted();
    }

    @Test
    void completePaymentRejectsMissingOrBlankBankTransactionId() {
        assertThrows(IllegalArgumentException.class,
            () -> simplePaymentService.completePayment("REF-123", null));
        assertThrows(IllegalArgumentException.class,
            () -> simplePaymentService.completePayment("REF-123", "  "));

        verify(paymentRepository, never()).findByReferenceCodeWithLock(anyString());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void completePaymentPublishesOnlyAfterPendingPaymentIsUpdated() {
        testPayment.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        when(paymentRepository.findByReferenceCodeWithLock("REF-123"))
            .thenReturn(Optional.of(testPayment));

        boolean completed = simplePaymentService.completePayment("REF-123", "BANK-1");

        assertTrue(completed);
        assertEquals(PaymentStatus.COMPLETED, testPayment.getStatus());
        assertEquals("BANK-1", testPayment.getBankTransactionId());
        verify(paymentRepository).save(testPayment);
        verify(eventPublisher).publishEvent(any());
        verify(paymentMetricsService).incrementPaymentCompleted();
    }

    @Test
    void completePaymentTrimsBankTransactionIdBeforeCheckingAndSaving() {
        testPayment.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        when(paymentRepository.findByReferenceCodeWithLock("REF-123"))
            .thenReturn(Optional.of(testPayment));

        assertTrue(simplePaymentService.completePayment("REF-123", " BANK-1 "));

        assertEquals("BANK-1", testPayment.getBankTransactionId());
        verify(paymentRepository).existsByBankTransactionId("BANK-1");
    }

    @Test
    void reconciliationDoesNotCompletePaymentWhenBankAmountDiffers() {
        when(paymentRepository.findActivePendingPayments(any()))
            .thenReturn(List.of(testPayment));
        when(bankApiService.findCompletedTransactionByReference("REF-123"))
            .thenReturn(java.util.Optional.of(new BankApiService.BankTransactionDetails(
                "BANK-2",
                "REF-123",
                new BigDecimal("99999"),
                "mismatch",
                "COMPLETED",
                LocalDateTime.now()
            )));

        simplePaymentService.checkPendingPayments();

        verify(paymentRepository, never()).save(testPayment);
        verify(eventPublisher, never()).publishEvent(any());
    }
}
