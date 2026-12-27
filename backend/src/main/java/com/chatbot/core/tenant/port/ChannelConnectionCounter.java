package com.chatbot.core.tenant.port;

import java.util.Set;

public interface ChannelConnectionCounter {
    Set<String> channelKeys();

    long countActiveConnections(Long tenantId, String channelKey);
}
