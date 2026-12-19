package com.chatbot.config;

import com.chatbot.core.notification.websocket.NotificationWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RedisNotificationMessageListenerTest {

    @Mock
    private NotificationWebSocketHandler notificationWebSocketHandler;

    @Test
    void routesRedisNotificationAndForwardsTenantPayloadToLocalSessions() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        RedisNotificationMessageListener listener =
                new RedisNotificationMessageListener(notificationWebSocketHandler, objectMapper);
        String redisMessage = objectMapper.writeValueAsString(Map.of(
                "tenantId", 23L,
                "type", "TENANT_ALERT",
                "message", "An alert"
        ));

        listener.handleMessage(redisMessage);

        ArgumentCaptor<Object> payloadCaptor = ArgumentCaptor.forClass(Object.class);
        verify(notificationWebSocketHandler).broadcastToTenantLocal(
                org.mockito.ArgumentMatchers.eq(23L),
                payloadCaptor.capture());
        Map<?, ?> payload = assertInstanceOf(Map.class, payloadCaptor.getValue());
        assertEquals(23, ((Number) payload.get("tenantId")).intValue());
        assertEquals("TENANT_ALERT", payload.get("type"));
        assertEquals("An alert", payload.get("message"));
    }
}
