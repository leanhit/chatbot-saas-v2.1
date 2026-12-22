package com.chatbot.core.payment.merchant.security;

import com.chatbot.core.payment.merchant.repository.MerchantApiKeyRepository;
import com.chatbot.core.tenant.security.TenantSecurityEvaluator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("merchantApiKeySecurity")
@RequiredArgsConstructor
public class MerchantApiKeySecurityEvaluator {

    private final MerchantApiKeyRepository merchantApiKeyRepository;
    private final TenantSecurityEvaluator tenantSecurityEvaluator;

    public boolean isTenantOwner(Long apiKeyId) {
        return merchantApiKeyRepository.findById(apiKeyId)
            .map(apiKey -> tenantSecurityEvaluator.isTenantOwner(apiKey.getTenantId()))
            .orElse(false);
    }
}
