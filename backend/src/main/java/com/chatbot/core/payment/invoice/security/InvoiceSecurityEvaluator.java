package com.chatbot.core.payment.invoice.security;

import com.chatbot.core.payment.invoice.repository.InvoiceRepository;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import com.chatbot.core.tenant.security.TenantSecurityEvaluator;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component("invoiceSecurity")
public class InvoiceSecurityEvaluator {

    private final InvoiceRepository invoiceRepository;
    private final PaymentContextService paymentContextService;
    private final TenantSecurityEvaluator tenantSecurityEvaluator;

    public InvoiceSecurityEvaluator(
            InvoiceRepository invoiceRepository,
            PaymentContextService paymentContextService,
            TenantSecurityEvaluator tenantSecurityEvaluator) {
        this.invoiceRepository = invoiceRepository;
        this.paymentContextService = paymentContextService;
        this.tenantSecurityEvaluator = tenantSecurityEvaluator;
    }

    public boolean canReadInvoice(String invoiceNumber, Object principal) {
        return invoiceRepository.findByInvoiceNumber(invoiceNumber)
            .map(invoice -> tenantSecurityEvaluator.isTenantOwner(invoice.getTenantId())
                || principal instanceof UserDetails userDetails
                    && Objects.equals(invoice.getUserId(), paymentContextService.extractUserId(userDetails)))
            .orElse(false);
    }
}
