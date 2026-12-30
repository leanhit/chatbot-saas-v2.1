package com.chatbot.core.payment.gateway.port;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Port for bank webhook payment verification/completion.
 * Implemented by transaction-side adapter; keeps gateway
 * decoupled from transaction services/entities.
 */
public interface BankPaymentPort {

    Optional<BankPaymentInfo> findByReference(String referenceCode);

    boolean completePayment(String referenceCode, String bankTransactionId);

    record BankPaymentInfo(BigDecimal amount, boolean completed, String bankTransactionId) {
    }
}
