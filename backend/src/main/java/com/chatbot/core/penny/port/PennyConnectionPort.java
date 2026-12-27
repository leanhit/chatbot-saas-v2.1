package com.chatbot.core.penny.port;

import java.util.List;
import java.util.UUID;

public interface PennyConnectionPort {
    List<UUID> findActiveConnectionIds(String botId, Long tenantId);
}
