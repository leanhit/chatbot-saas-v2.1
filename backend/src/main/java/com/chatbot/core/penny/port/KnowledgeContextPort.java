package com.chatbot.core.penny.port;

import java.util.UUID;

public interface KnowledgeContextPort {
    boolean isEnabled();

    String searchAndFormatContext(UUID botId, Long tenantId, String userQuery);
}
