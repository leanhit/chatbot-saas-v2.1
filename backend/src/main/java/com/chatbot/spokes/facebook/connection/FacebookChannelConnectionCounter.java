package com.chatbot.spokes.facebook.connection;

import com.chatbot.core.tenant.port.ChannelConnectionCounter;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class FacebookChannelConnectionCounter implements ChannelConnectionCounter {

    private final FacebookConnectionRepository repository;

    @Override
    public Set<String> channelKeys() {
        return Set.of("FACEBOOK");
    }

    @Override
    public long countActiveConnections(Long tenantId, String channelKey) {
        Long count = repository.countByTenantIdAndIsActiveTrue(tenantId);
        return count == null ? 0 : count;
    }
}
