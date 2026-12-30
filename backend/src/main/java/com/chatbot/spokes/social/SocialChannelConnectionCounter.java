package com.chatbot.spokes.social;

import com.chatbot.core.kernel.port.ChannelConnectionCounter;
import com.chatbot.spokes.social.model.SocialChannelAccount;
import com.chatbot.spokes.social.repository.SocialChannelAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class SocialChannelConnectionCounter implements ChannelConnectionCounter {

    private final SocialChannelAccountRepository repository;

    @Override
    public Set<String> channelKeys() {
        return Set.of("ZALO", "INSTAGRAM");
    }

    @Override
    public long countActiveConnections(Long tenantId, String channelKey) {
        try {
            return repository.countByTenantIdAndChannelAndActiveTrue(
                    tenantId, SocialChannelAccount.Channel.valueOf(channelKey));
        } catch (IllegalArgumentException e) {
            return 0;
        }
    }
}
