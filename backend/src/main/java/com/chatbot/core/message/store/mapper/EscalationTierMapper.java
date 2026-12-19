package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.EscalationTierResponse;
import com.chatbot.core.message.store.model.EscalationTier;
import org.springframework.stereotype.Component;

/**
 * Mapping EscalationTier → EscalationTierResponse.
 */
@Component
public class EscalationTierMapper {

    public EscalationTierResponse toResponse(EscalationTier t) {
        if (t == null) return null;
        return EscalationTierResponse.builder()
                .id(t.getId()).level(t.getLevel()).name(t.getName()).timeoutSeconds(t.getTimeoutSeconds()).active(t.getActive()).description(t.getDescription()).requiredRole(t.getRequiredRole()).tenantId(t.getTenantId())
                .build();
    }
}
