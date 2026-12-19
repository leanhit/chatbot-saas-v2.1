package com.chatbot.core.notification.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationWebSocketHandlerTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;
    @Mock
    private WebSocketSession session;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private NotificationWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        handler = new NotificationWebSocketHandler(objectMapper, redisTemplate);
    }

    @Test
    void priorityBroadcastCopiesImmutableNotificationMap() throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("email", "agent@example.test");
        attributes.put("userId", 42L);
        when(session.getId()).thenReturn("session-1");
        when(session.getAttributes()).thenReturn(attributes);
        when(session.isOpen()).thenReturn(true);
        handler.afterConnectionEstablished(session);

        Map<String, Object> notification = Map.of("type", "ALERT");
        handler.sendToUserWithPriority(42L, notification, "high");

        ArgumentCaptor<TextMessage> messageCaptor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(messageCaptor.capture());
        var payload = objectMapper.readTree(messageCaptor.getValue().getPayload());
        assertEquals("ALERT", payload.get("type").asText());
        assertEquals("high", payload.get("priority").asText());
        assertFalse(notification.containsKey("priority"));
    }

    @Test
    void tenantBroadcastSendsSamePayloadLocallyAndThroughRedis() throws Exception {
        Map<String, Object> attributes = tenantAttributes(23L);
        when(session.getId()).thenReturn("session-2");
        when(session.getAttributes()).thenReturn(attributes);
        when(session.isOpen()).thenReturn(true);
        handler.afterConnectionEstablished(session);

        Map<String, Object> notification = Map.of("type", "TENANT_ALERT");
        handler.broadcastToTenant(23L, notification);

        ArgumentCaptor<TextMessage> websocketMessage = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(websocketMessage.capture());
        ArgumentCaptor<String> redisMessage = ArgumentCaptor.forClass(String.class);
        verify(redisTemplate).convertAndSend(eq("websocket:notification"), redisMessage.capture());

        JsonNode websocketPayload = objectMapper.readTree(websocketMessage.getValue().getPayload());
        JsonNode redisPayload = objectMapper.readTree(redisMessage.getValue());
        assertEquals(redisPayload, websocketPayload);
        assertEquals("TENANT_ALERT", websocketPayload.get("type").asText());
        assertEquals(23L, websocketPayload.get("tenantId").asLong());
        assertFalse(notification.containsKey("tenantId"));
    }

    @Test
    void tenantBroadcastWrapsNonMapPayloadWithTenantId() throws Exception {
        when(session.getId()).thenReturn("session-3");
        when(session.getAttributes()).thenReturn(tenantAttributes(24L));
        when(session.isOpen()).thenReturn(true);
        handler.afterConnectionEstablished(session);

        handler.broadcastToTenant(24L, "TENANT_ALERT");

        ArgumentCaptor<TextMessage> websocketMessage = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(websocketMessage.capture());
        JsonNode payload = objectMapper.readTree(websocketMessage.getValue().getPayload());
        assertEquals("TENANT_ALERT", payload.get("data").asText());
        assertEquals(24L, payload.get("tenantId").asLong());
    }

    private static Map<String, Object> tenantAttributes(Long tenantId) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("email", "agent@example.test");
        attributes.put("tenantId", tenantId);
        return attributes;
    }
}
