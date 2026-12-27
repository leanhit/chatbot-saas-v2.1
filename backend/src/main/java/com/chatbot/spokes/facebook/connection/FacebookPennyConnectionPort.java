package com.chatbot.spokes.facebook.connection;

import com.chatbot.core.penny.port.PennyConnectionPort;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FacebookPennyConnectionPort implements PennyConnectionPort {

    private final FacebookConnectionRepository repository;

    @Override
    public List<UUID> findActiveConnectionIds(String botId, Long tenantId) {
        List<FacebookConnection> connections = tenantId != null
                ? repository.findAllByBotIdAndTenantIdAndIsActiveTrue(botId, tenantId)
                : repository.findAllByBotIdAndIsActiveTrue(botId);
        if (connections == null) {
            return List.of();
        }
        return connections.stream()
                .map(FacebookConnection::getId)
                .toList();
    }
}
