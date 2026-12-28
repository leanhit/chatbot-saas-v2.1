package com.chatbot.core.payment.invoice.port;

import java.util.Optional;

public interface InvoicePlanPort {
    Optional<String> findPackageName(String packageId);
}
