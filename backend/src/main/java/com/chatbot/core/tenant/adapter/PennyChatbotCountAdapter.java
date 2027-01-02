package com.chatbot.core.tenant.adapter;

import com.chatbot.core.penny.port.PennyChatbotCountPort;
import com.chatbot.core.penny.repository.PennyBotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PennyChatbotCountAdapter implements PennyChatbotCountPort {

    private final PennyBotRepository pennyBotRepository;

    @Override
    public long countActiveChatbots(Long tenantId) {
        return pennyBotRepository.countByTenantIdAndIsActiveTrue(tenantId);
    }
}
