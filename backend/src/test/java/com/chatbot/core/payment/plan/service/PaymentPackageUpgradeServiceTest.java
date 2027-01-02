package com.chatbot.core.payment.plan.service;

import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.plan.model.PackageUpgradeAudit;
import com.chatbot.core.payment.plan.model.PackageUpgradeAudit.UpgradeStatus;
import com.chatbot.core.payment.plan.port.PackageUpgradePaymentPort;
import com.chatbot.core.payment.plan.port.PackageUpgradePaymentPort.UpgradePaymentSnapshot;
import com.chatbot.core.payment.plan.port.PaymentTenantPackagePort;
import com.chatbot.core.payment.plan.repository.PackageRepository;
import com.chatbot.core.payment.plan.repository.PackageUpgradeAuditRepository;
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
    @Mock private PackageUpgradePaymentPort packageUpgradePaymentPort;
    @Mock private PaymentAuditService paymentAuditService;
    @Mock private PaymentTenantPackagePort tenantPackagePort;

    private PaymentPackageUpgradeService service;
    private UpgradePaymentSnapshot payment;

    @BeforeEach
    void setUp() {
        service = new PaymentPackageUpgradeService(
            auditRepository,
            packageRepository,
            packageService,
            packageUpgradePaymentPort,
            paymentAuditService,
            tenantPackagePort
        );
        payment = new UpgradePaymentSnapshot(
            "PAY-1", 7L, 9L, new BigDecimal("5000"), "pro", true);
        when(packageUpgradePaymentPort.findByReferenceCodeWithLock("PAY-1"))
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

        verify(packageUpgradePaymentPort, never()).creditUserBalance(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any());
        verify(tenantPackagePort, never()).upgradeTenantPackage(9L, "pro");
        verify(auditRepository, never()).save(existing);
    }

    @Test
    void doesNotUpgradePaymentThatIsNotCompleted() {
        UpgradePaymentSnapshot notCompleted = new UpgradePaymentSnapshot(
            "PAY-1", 7L, 9L, new BigDecimal("5000"), "pro", false);
        when(packageUpgradePaymentPort.findByReferenceCodeWithLock("PAY-1"))
            .thenReturn(Optional.of(notCompleted));

        assertFalse(service.processPackageUpgrade(payment));

        verify(auditRepository, never()).findByPaymentReferenceCode("PAY-1");
        verify(packageUpgradePaymentPort, never()).creditUserBalance(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsEventDetailsThatDoNotMatchStoredPayment() {
        UpgradePaymentSnapshot mismatchedEvent = new UpgradePaymentSnapshot(
            "PAY-1", 8L, 9L, new BigDecimal("5000"), "pro", true);

        assertThrows(IllegalStateException.class, () ->
            service.processPackageUpgrade(mismatchedEvent));

        verify(auditRepository, never()).findByPaymentReferenceCode("PAY-1");
    }
}
