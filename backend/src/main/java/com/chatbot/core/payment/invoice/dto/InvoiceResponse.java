package com.chatbot.core.payment.invoice.dto;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Builder
public record InvoiceResponse(
        Long id,
        String invoiceNumber,
        Long paymentId,
        Long userId,
        Long tenantId,
        String userEmail,
        String userName,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String currency,
        String discountCode,
        String packageId,
        String packageName,
        String status,
        String notes,
        String paymentMethod,
        String paymentReference,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime dueDate,
        LocalDateTime paidAt
) {}
