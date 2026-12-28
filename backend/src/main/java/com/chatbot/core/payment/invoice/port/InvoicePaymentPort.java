package com.chatbot.core.payment.invoice.port;

import java.math.BigDecimal;
import java.util.Optional;

public interface InvoicePaymentPort {
    Optional<PaymentSnapshot> findByReferenceCode(String referenceCode);

    record PaymentSnapshot(
            Long id,
            Long userId,
            Long tenantId,
            BigDecimal amount,
            String status) {
    }
}
