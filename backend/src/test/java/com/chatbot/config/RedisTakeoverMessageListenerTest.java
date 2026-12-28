package com.chatbot.config;

import com.chatbot.core.message.store.takeover.websocket.TakeoverWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.mockito.Mockito.*;

class RedisTakeoverMessageListenerTest {

    @Test
    void routesTenantBroadcastToLocalSessionsWithoutRepublishing() throws Exception {
        TakeoverWebSocketHandler handler = mock(TakeoverWebSocketHandler.class);
        ObjectMapper objectMapper = new ObjectMapper();
        RedisTakeoverMessageListener listener = new RedisTakeoverMessageListener(handler, objectMapper);
        String json = objectMapper.writeValueAsString(Map.of(
                "tenantId", 7L,
                "type", "TAKEOVER_STARTED"
        ));

        listener.handleMessage(json);

        verify(handler).broadcastToTenantLocal(7L, json);
        verify(handler, never()).broadcastToTenant(any(), any());
    }
}
