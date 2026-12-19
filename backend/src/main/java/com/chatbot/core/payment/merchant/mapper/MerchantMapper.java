package com.chatbot.core.payment.merchant.mapper;

import com.chatbot.core.payment.merchant.dto.MerchantApiKeyResponse;
import com.chatbot.core.payment.merchant.dto.MerchantPaymentResponse;
import com.chatbot.core.payment.merchant.dto.MerchantPaymentSessionResponse;
import com.chatbot.core.payment.merchant.model.MerchantApiKey;
import com.chatbot.core.payment.merchant.model.MerchantPaymentSession;
import org.springframework.stereotype.Component;

/**
 * Mapping merchant entities → response DTOs.
 */
@Component
public class MerchantMapper {

    public MerchantApiKeyResponse toResponse(MerchantApiKey key) {
        return toResponse(key, false);
    }

    public MerchantApiKeyResponse toResponse(MerchantApiKey key, boolean includeSecrets) {
        if (key == null) return null;
        MerchantApiKeyResponse.MerchantApiKeyResponseBuilder b = MerchantApiKeyResponse.builder()
                .id(key.getId())
                .tenantId(key.getTenantId())
                .apiKey(key.getApiKey())
                .name(key.getName())
                .description(key.getDescription())
                .webhookUrl(key.getWebhookUrl())
                .isActive(key.getIsActive())
                .rateLimitPerMinute(key.getRateLimitPerMinute())
                .lastUsedAt(key.getLastUsedAt())
                .usageCount(key.getUsageCount())
                .expiresAt(key.getExpiresAt())
                .createdAt(key.getCreatedAt())
                .updatedAt(key.getUpdatedAt());
        if (includeSecrets) {
            b.apiSecret(key.getApiSecret())
             .webhookSecret(key.getWebhookSecret());
        }
        return b.build();
    }

    public MerchantPaymentResponse toResponse(MerchantPaymentSession session, String checkoutUrl) {
        return MerchantPaymentResponse.builder()
                .sessionId(session.getSessionId())
                .merchantOrderId(session.getMerchantOrderId())
                .amount(session.getAmount())
                .currency(session.getCurrency())
                .description(session.getDescription())
                .status(session.getStatus().name())
                .checkoutUrl(checkoutUrl)
                .expiresAt(session.getExpiresAt())
                .createdAt(session.getCreatedAt())
                .build();
    }

    public MerchantPaymentSessionResponse toResponse(MerchantPaymentSession s) {
        if (s == null) return null;
        return MerchantPaymentSessionResponse.builder()
                .id(s.getId())
                .sessionId(s.getSessionId())
                .merchantId(s.getMerchantId())
                .tenantId(s.getTenantId())
                .merchantOrderId(s.getMerchantOrderId())
                .amount(s.getAmount())
                .currency(s.getCurrency())
                .description(s.getDescription())
                .returnUrl(s.getReturnUrl())
                .cancelUrl(s.getCancelUrl())
                .metadata(s.getMetadata())
                .status(s.getStatus() != null ? s.getStatus().name() : null)
                .paymentReferenceCode(s.getPaymentReferenceCode())
                .bankTransactionId(s.getBankTransactionId())
                .expiresAt(s.getExpiresAt())
                .completedAt(s.getCompletedAt())
                .cancelledAt(s.getCancelledAt())
                .failedAt(s.getFailedAt())
                .failureReason(s.getFailureReason())
                .webhookSentAt(s.getWebhookSentAt())
                .webhookStatus(s.getWebhookStatus())
                .webhookRetryCount(s.getWebhookRetryCount())
                .createdAt(s.getCreatedAt())
                .updatedAt(s.getUpdatedAt())
                .build();
    }
}
