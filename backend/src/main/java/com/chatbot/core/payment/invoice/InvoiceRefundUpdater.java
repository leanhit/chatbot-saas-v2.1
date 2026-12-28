package com.chatbot.core.payment.invoice;

import com.chatbot.core.payment.invoice.model.Invoice;
import com.chatbot.core.payment.invoice.repository.InvoiceRepository;
import com.chatbot.core.payment.transaction.port.RefundInvoiceUpdater;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InvoiceRefundUpdater implements RefundInvoiceUpdater {

    private final InvoiceRepository invoiceRepository;

    @Override
    public void markRefunded(String paymentReferenceCode, Long tenantId) {
        invoiceRepository.findByPaymentReferenceAndTenantId(paymentReferenceCode, tenantId)
                .ifPresent(invoice -> {
                    invoice.setStatus(Invoice.InvoiceStatus.REFUNDED);
                    invoiceRepository.save(invoice);
                });
    }
}
