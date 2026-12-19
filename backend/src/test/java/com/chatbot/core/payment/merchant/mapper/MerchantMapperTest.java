package com.chatbot.core.payment.merchant.mapper;

import com.chatbot.core.payment.merchant.dto.MerchantApiKeyResponse;
import com.chatbot.core.payment.merchant.dto.MerchantPaymentResponse;
import com.chatbot.core.payment.merchant.dto.MerchantPaymentSessionResponse;
import com.chatbot.core.payment.merchant.model.MerchantApiKey;
import com.chatbot.core.payment.merchant.model.MerchantPaymentSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MerchantMapperTest {

    private final MerchantMapper mapper = new MerchantMapper();

    @Test
    void mapsApiKeyAndHidesSecretsByDefault() {
        MerchantApiKey key = MerchantApiKey.builder()
                .id(1L)
                .tenantId(2L)
                .apiKey("pk_test")
                .apiSecret("sk_secret")
                .name("Checkout")
                .description("Payments")
                .webhookUrl("https://example.test/webhook")
                .webhookSecret("wh_secret")
                .isActive(true)
                .rateLimitPerMinute(60)
                .usageCount(7L)
                .build();

        MerchantApiKeyResponse hidden = mapper.toResponse(key);
        assertEquals("pk_test", hidden.apiKey());
        assertEquals("Checkout", hidden.name());
        assertEquals(2L, hidden.tenantId());
        assertNull(hidden.apiSecret());
        assertNull(hidden.webhookSecret());

        MerchantApiKeyResponse revealed = mapper.toResponse(key, true);
        assertEquals("sk_secret", revealed.apiSecret());
        assertEquals("wh_secret", revealed.webhookSecret());
        assertNull(mapper.toResponse((MerchantApiKey) null));
        assertNull(mapper.toResponse(null, true));
    }

    @Test
    void mapsPaymentResponseAndSessionFields() {
        LocalDateTime expiresAt = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 1, 3, 4, 5);
        MerchantPaymentSession session = MerchantPaymentSession.builder()
                .id(11L)
                .sessionId("session-1")
                .merchantId(12L)
                .tenantId(2L)
                .merchantOrderId("order-1")
                .amount(BigDecimal.valueOf(150000))
                .currency("VND")
                .description("Coffee")
                .returnUrl("https://example.test/return")
                .cancelUrl("https://example.test/cancel")
                .metadata("{\"cart\":\"1\"}")
                .status(MerchantPaymentSession.SessionStatus.PENDING)
                .expiresAt(expiresAt)
                .build();
        session.setCreatedAt(createdAt);

        MerchantPaymentResponse response = mapper.toResponse(session, "https://checkout.test/session-1");
        assertEquals("session-1", response.sessionId());
        assertEquals("order-1", response.merchantOrderId());
        assertEquals(BigDecimal.valueOf(150000), response.amount());
        assertEquals("VND", response.currency());
        assertEquals("Coffee", response.description());
        assertEquals("PENDING", response.status());
        assertEquals("https://checkout.test/session-1", response.checkoutUrl());
        assertEquals(expiresAt, response.expiresAt());
        assertEquals(createdAt, response.createdAt());

        MerchantPaymentSessionResponse sessionResponse = mapper.toResponse(session);
        assertEquals(11L, sessionResponse.id());
        assertEquals("session-1", sessionResponse.sessionId());
        assertEquals(12L, sessionResponse.merchantId());
        assertEquals(2L, sessionResponse.tenantId());
        assertEquals("order-1", sessionResponse.merchantOrderId());
        assertEquals("PENDING", sessionResponse.status());
        assertNull(mapper.toResponse((MerchantPaymentSession) null));
    }
}
