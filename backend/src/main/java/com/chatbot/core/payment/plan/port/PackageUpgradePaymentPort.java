package com.chatbot.core.payment.plan.port;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Port for package-upgrade payment/balance operations.
 * Implemented by transaction-side adapter; keeps plan
 * decoupled from transaction entities/services.
 */
public interface PackageUpgradePaymentPort {

    Optional<UpgradePaymentSnapshot> findByReferenceCodeWithLock(String referenceCode);

    boolean hasSufficientBalance(Long userId, BigDecimal amount);

    void creditUserBalance(Long userId, BigDecimal amount, String referenceCode);

    void deductUserBalance(Long userId, BigDecimal amount);

    record UpgradePaymentSnapshot(
            String referenceCode,
            Long userId,
            Long tenantId,
            BigDecimal amount,
            String targetPackageId,
            boolean completed) {
    }
}
