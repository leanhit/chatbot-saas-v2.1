package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.SLAConfigurationResponse;
import com.chatbot.core.message.store.model.SLAConfiguration;
import org.springframework.stereotype.Component;

/**
 * Mapping SLAConfiguration → SLAConfigurationResponse.
 */
@Component
public class SLAConfigurationMapper {

    public SLAConfigurationResponse toResponse(SLAConfiguration c) {
        if (c == null) return null;
        return SLAConfigurationResponse.builder()
                .id(c.getId()).customerTier(c.getCustomerTier()).expectedResponseTime(c.getExpectedResponseTime()).maxBreachCount(c.getMaxBreachCount()).active(c.getActive()).description(c.getDescription()).tenantId(c.getTenantId())
                .build();
    }
}
