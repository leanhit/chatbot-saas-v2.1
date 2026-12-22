package com.chatbot.core.payment.plan.service;

import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.plan.model.PackageUpgradeAudit;
import com.chatbot.core.payment.plan.model.PackageUpgradeAudit.UpgradeStatus;
import com.chatbot.core.payment.plan.repository.PackageRepository;
import com.chatbot.core.payment.plan.repository.PackageUpgradeAuditRepository;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.transaction.service.BalanceService;
import com.chatbot.core.tenant.service.TenantPackageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentPackageUpgradeServiceTest {
    @Mock private PackageUpgradeAuditRepository auditRepository;
    @Mock private PackageRepository packageRepository;
    @Mock private PackageService packageService;
    @Mock private BalanceService balanceService;
    @Mock private PaymentAuditService paymentAuditService;
    @Mock private TenantPackageService tenantPackageService;
    @Mock private SimplePaymentRepository paymentRepository;

    private PaymentPackageUpgradeService service;
    private SimplePayment payment;

    @BeforeEach
    void setUp() {
        service = new PaymentPackageUpgradeService(
            auditRepository,
            packageRepository,
            packageService,
            balanceService,
            paymentAuditService,
            tenantPackageService,
            paymentRepository
        );
        payment = SimplePayment.builder()
            .referenceCode("PAY-1")
            .userId(7L)
            .tenantId(9L)
            .amount(new BigDecimal("5000"))
            .targetPackageId("pro")
            .status(PaymentStatus.COMPLETED)
            .build();
        when(paymentRepository.findByReferenceCodeWithLock("PAY-1"))
            .thenReturn(Optional.of(payment));
    }

    @Test
    void repeatedCompletionDoesNotRepeatPackageUpgradeOrCredit() {
        PackageUpgradeAudit existing = PackageUpgradeAudit.builder()
            .paymentReferenceCode("PAY-1")
            .userId(7L)
            .tenantId(9L)
            .toPackageId("pro")
            .paymentAmount(new BigDecimal("5000"))
            .upgradeStatus(UpgradeStatus.SUCCESS)
            .build();
        when(auditRepository.findByPaymentReferenceCode("PAY-1"))
            .thenReturn(List.of(existing));

        assertTrue(service.processPackageUpgrade(payment));

        verify(balanceService, never()).creditUserBalance(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any());
        verify(tenantPackageService, never()).upgradeTenantPackage(9L, "pro");
        verify(auditRepository, never()).save(existing);
    }

    @Test
    void doesNotUpgradePaymentThatIsNotCompleted() {
        payment.setStatus(PaymentStatus.PENDING);

        assertFalse(service.processPackageUpgrade(payment));

        verify(auditRepository, never()).findByPaymentReferenceCode("PAY-1");
        verify(balanceService, never()).creditUserBalance(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsEventDetailsThatDoNotMatchStoredPayment() {
        SimplePayment mismatchedEvent = SimplePayment.builder()
            .referenceCode("PAY-1")
            .userId(8L)
            .tenantId(9L)
            .amount(new BigDecimal("5000"))
            .targetPackageId("pro")
            .build();

        assertThrows(IllegalStateException.class, () ->
            service.processPackageUpgrade(mismatchedEvent));

        verify(auditRepository, never()).findByPaymentReferenceCode("PAY-1");
    }
}
