package com.chatbot.core.payment.transaction.port;

public interface RefundInvoiceUpdater {
    void markRefunded(String paymentReferenceCode, Long tenantId);
}
