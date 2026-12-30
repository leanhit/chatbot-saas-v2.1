package com.chatbot.core.webchat.service;

import com.chatbot.core.kernel.port.ChannelConnectionCounter;
import com.chatbot.core.webchat.repository.WebWidgetConnectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class WebChatChannelConnectionCounter implements ChannelConnectionCounter {

    private final WebWidgetConnectionRepository repository;

    @Override
    public Set<String> channelKeys() {
        return Set.of("WEB");
    }

    @Override
    public long countActiveConnections(Long tenantId, String channelKey) {
        return repository.countByTenantIdAndIsActiveTrue(tenantId);
    }
}
