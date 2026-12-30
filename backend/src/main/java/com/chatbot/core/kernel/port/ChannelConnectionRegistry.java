package com.chatbot.core.kernel.port;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ChannelConnectionRegistry {

    private final List<ChannelConnectionCounter> counters;

    public ChannelConnectionRegistry(List<ChannelConnectionCounter> counters) {
        this.counters = counters;
    }

    public long countActiveConnections(Long tenantId, String channelKey) {
        if (tenantId == null || channelKey == null) {
            return 0;
        }
        String normalized = channelKey.trim().toUpperCase();
        for (ChannelConnectionCounter counter : counters) {
            if (counter.channelKeys().contains(normalized)) {
                return counter.countActiveConnections(tenantId, normalized);
            }
        }
        return 0;
    }
}
