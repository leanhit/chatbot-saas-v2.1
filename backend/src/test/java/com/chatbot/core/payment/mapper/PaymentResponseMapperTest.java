package com.chatbot.core.payment.mapper;

import com.chatbot.core.payment.gateway.mapper.WebhookMapper;
import com.chatbot.core.payment.gateway.model.Webhook;
import com.chatbot.core.payment.invoice.mapper.InvoiceMapper;
import com.chatbot.core.payment.invoice.model.Invoice;
import com.chatbot.core.payment.plan.mapper.DiscountMapper;
import com.chatbot.core.payment.plan.mapper.PackageMapper;
import com.chatbot.core.payment.plan.model.Discount;
import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.mapper.DepositMapper;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class PaymentResponseMapperTest {

    @Test
    void mapsInvoicePackageDiscountAndWebhookResponses() {
        Invoice invoice = Invoice.builder()
                .id(1L)
                .invoiceNumber("INV-1")
                .paymentId(2L)
                .userId(3L)
                .tenantId(4L)
                .userEmail("user@example.test")
                .userName("User")
                .subtotal(BigDecimal.valueOf(100000))
                .discountAmount(BigDecimal.valueOf(10000))
                .taxAmount(BigDecimal.valueOf(9000))
                .totalAmount(BigDecimal.valueOf(99000))
                .currency("VND")
                .status(Invoice.InvoiceStatus.PAID)
                .build();

        assertEquals("INV-1", new InvoiceMapper().toResponse(invoice).invoiceNumber());
        assertEquals("PAID", new InvoiceMapper().toResponse(invoice).status());
        assertNull(new InvoiceMapper().toResponse(null));

        Package packageEntity = Package.builder()
                .id(10L)
                .packageId("pro")
                .name("Pro")
                .price(BigDecimal.valueOf(299000))
                .currency("VND")
                .duration("1 month")
                .messageLimit(1000)
                .chatbotLimit(10)
                .hasPrioritySupport(true)
                .hasAnalytics(true)
                .hasAdvancedAnalytics(false)
                .hasCustomIntegrations(false)
                .hasDedicatedSupport(false)
                .hasCustomFeatures(false)
                .hasSlaGuarantee(false)
                .isActive(true)
                .sortOrder(2)
                .badge("POPULAR")
                .build();
        assertEquals("pro", new PackageMapper().toResponse(packageEntity).packageId());
        assertEquals(false, new PackageMapper().toResponse(packageEntity).hasAdvancedAnalytics());
        assertNull(new PackageMapper().toResponse(null));

        Discount discount = Discount.builder()
                .id(20L)
                .code("WELCOME10")
                .name("Welcome")
                .discountType(Discount.DiscountType.PERCENTAGE)
                .discountValue(BigDecimal.valueOf(10))
                .usageCount(3)
                .isActive(true)
                .build();
        assertEquals("WELCOME10", new DiscountMapper().toResponse(discount).code());
        assertEquals(Discount.DiscountType.PERCENTAGE, new DiscountMapper().toResponse(discount).discountType());
        assertNull(new DiscountMapper().toResponse(null));

        Webhook webhook = Webhook.builder()
                .id(30L)
                .name("Payment hook")
                .url("https://example.test/payment")
                .isActive(true)
                .eventTypes(EnumSet.of(Webhook.WebhookEventType.PAYMENT_COMPLETED))
                .retryCount(3)
                .status("ACTIVE")
                .secret("never-expose")
                .build();
        var webhookResponse = new WebhookMapper().toResponse(webhook);
        assertEquals("Payment hook", webhookResponse.name());
        assertEquals(java.util.Set.of("PAYMENT_COMPLETED"), webhookResponse.eventTypes());
        assertFalse(webhookResponse.toString().contains("never-expose"));
        assertNull(new WebhookMapper().toResponse(null));
    }

    @Test
    void mapsDepositAndKeepsLegacyBankDefaults() {
        LocalDateTime expiresAt = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 1, 3, 4, 5);
        SimplePayment payment = SimplePayment.builder()
                .id(40L)
                .referenceCode("PAY-40")
                .amount(BigDecimal.valueOf(500000))
                .currency("VND")
                .status(PaymentStatus.PENDING)
                .expiresAt(expiresAt)
                .createdAt(createdAt)
                .build();

        DepositResponse response = new DepositMapper().toResponse(payment, "qr-content");

        assertEquals(40L, response.getId());
        assertEquals("PAY-40", response.getReferenceCode());
        assertEquals("PENDING", response.getStatus());
        assertEquals("qr-content", response.getQrContent());
        assertEquals("1234567890", response.getBankAccountNumber());
        assertEquals("CHATBOT SaaS", response.getBankAccountName());
        assertEquals("Vietcombank", response.getBankName());
        assertEquals(expiresAt, response.getExpiresAt());
        assertEquals(createdAt, response.getCreatedAt());
    }
}
