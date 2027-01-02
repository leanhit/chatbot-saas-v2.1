package com.chatbot.core.payment.merchant.security;

import com.chatbot.core.payment.merchant.repository.MerchantApiKeyRepository;
import com.chatbot.core.payment.common.port.PaymentTenantAccessPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("merchantApiKeySecurity")
@RequiredArgsConstructor
public class MerchantApiKeySecurityEvaluator {

    private final MerchantApiKeyRepository merchantApiKeyRepository;
    private final PaymentTenantAccessPort tenantAccessPort;

    public boolean isTenantOwner(Long apiKeyId) {
        return merchantApiKeyRepository.findById(apiKeyId)
            .map(apiKey -> tenantAccessPort.isCurrentUserTenantOwner(apiKey.getTenantId()))
            .orElse(false);
    }
}
