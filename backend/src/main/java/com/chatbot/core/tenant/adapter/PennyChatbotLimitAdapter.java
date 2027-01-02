package com.chatbot.core.tenant.adapter;

import com.chatbot.core.penny.port.PennyChatbotLimitPort;
import com.chatbot.core.tenant.service.PackageLimitValidationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PennyChatbotLimitAdapter implements PennyChatbotLimitPort {

    private final PackageLimitValidationService packageLimitValidationService;

    @Override
    public void validateChatbotCreation(Long tenantId) {
        packageLimitValidationService.validateChatbotCreation(tenantId);
    }
}
