package com.chatbot.core.payment.transaction.port;

import java.math.BigDecimal;

public interface PaymentPlanPort {
    boolean isValidPackage(String packageId);

    boolean isPaymentAmountValid(String packageId, BigDecimal amount);

    BigDecimal getPackagePrice(String packageId);

    boolean canUpgradeToPackage(String currentPackageId, String targetPackageId);
}
