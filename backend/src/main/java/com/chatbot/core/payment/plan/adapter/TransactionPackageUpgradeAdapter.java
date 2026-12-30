package com.chatbot.core.payment.plan.adapter;

import com.chatbot.core.payment.plan.port.PackageUpgradePaymentPort;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.transaction.service.BalanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Adapter bridging plan package-upgrade needs to transaction
 * payment storage/balance. Single allowed plan -> transaction
 * dependency point for this flow.
 */
@Component
@RequiredArgsConstructor
public class TransactionPackageUpgradeAdapter implements PackageUpgradePaymentPort {

    private final SimplePaymentRepository paymentRepository;
    private final BalanceService balanceService;

    @Override
    public Optional<UpgradePaymentSnapshot> findByReferenceCodeWithLock(String referenceCode) {
        return paymentRepository.findByReferenceCodeWithLock(referenceCode)
                .map(this::toSnapshot);
    }

    @Override
    public boolean hasSufficientBalance(Long userId, BigDecimal amount) {
        return balanceService.hasSufficientBalance(userId, amount);
    }

    @Override
    public void creditUserBalance(Long userId, BigDecimal amount, String referenceCode) {
        balanceService.creditUserBalance(userId, amount, referenceCode);
    }

    @Override
    public void deductUserBalance(Long userId, BigDecimal amount) {
        balanceService.deductUserBalance(userId, amount);
    }

    private UpgradePaymentSnapshot toSnapshot(SimplePayment payment) {
        return new UpgradePaymentSnapshot(
                payment.getReferenceCode(),
                payment.getUserId(),
                payment.getTenantId(),
                payment.getAmount(),
                payment.getTargetPackageId(),
                payment.getStatus() == PaymentStatus.COMPLETED);
    }
}
