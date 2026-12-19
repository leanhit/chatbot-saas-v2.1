package com.chatbot.core.payment.invoice.mapper;

import com.chatbot.core.payment.invoice.dto.InvoiceResponse;
import com.chatbot.core.payment.invoice.model.Invoice;
import org.springframework.stereotype.Component;

/**
 * Mapping Invoice → InvoiceResponse.
 */
@Component
public class InvoiceMapper {

    public InvoiceResponse toResponse(Invoice inv) {
        if (inv == null) return null;
        return InvoiceResponse.builder()
                .id(inv.getId())
                .invoiceNumber(inv.getInvoiceNumber())
                .paymentId(inv.getPaymentId())
                .userId(inv.getUserId())
                .tenantId(inv.getTenantId())
                .userEmail(inv.getUserEmail())
                .userName(inv.getUserName())
                .subtotal(inv.getSubtotal())
                .discountAmount(inv.getDiscountAmount())
                .taxAmount(inv.getTaxAmount())
                .totalAmount(inv.getTotalAmount())
                .currency(inv.getCurrency())
                .discountCode(inv.getDiscountCode())
                .packageId(inv.getPackageId())
                .packageName(inv.getPackageName())
                .status(inv.getStatus() != null ? inv.getStatus().name() : null)
                .notes(inv.getNotes())
                .paymentMethod(inv.getPaymentMethod())
                .paymentReference(inv.getPaymentReference())
                .createdAt(inv.getCreatedAt())
                .updatedAt(inv.getUpdatedAt())
                .dueDate(inv.getDueDate())
                .paidAt(inv.getPaidAt())
                .build();
    }
}
