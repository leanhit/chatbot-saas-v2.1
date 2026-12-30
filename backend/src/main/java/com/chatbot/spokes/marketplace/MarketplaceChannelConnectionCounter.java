package com.chatbot.spokes.marketplace;

import com.chatbot.core.kernel.port.ChannelConnectionCounter;
import com.chatbot.spokes.marketplace.model.MarketplaceChannelAccount;
import com.chatbot.spokes.marketplace.repository.MarketplaceChannelAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class MarketplaceChannelConnectionCounter implements ChannelConnectionCounter {

    private final MarketplaceChannelAccountRepository repository;

    @Override
    public Set<String> channelKeys() {
        return Set.of("SHOPEE", "LAZADA", "TIKTOK", "OTHER");
    }

    @Override
    public long countActiveConnections(Long tenantId, String channelKey) {
        try {
            return repository.countByTenantIdAndProviderAndActiveTrue(
                    tenantId, MarketplaceChannelAccount.Provider.valueOf(channelKey));
        } catch (IllegalArgumentException e) {
            return 0;
        }
    }
}
