package com.chatbot.core.message.store.takeover.websocket;

import com.chatbot.core.message.store.takeover.model.TakeoverMessage;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.notification.websocket.NotificationWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TakeoverWebSocketHandlerSecurityTest {

    @Test
    void closesConnectionWithoutTenantIdOnEstablish() throws Exception {
        TakeoverWebSocketHandler handler = new TakeoverWebSocketHandler(
                new ObjectMapper(),
                mock(ConversationRepository.class),
                mock(NotificationWebSocketHandler.class),
                mock(RedisTemplate.class));
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("s-no-tenant");
        when(session.getAttributes()).thenReturn(new HashMap<>());

        handler.afterConnectionEstablished(session);

        verify(session).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void rejectsSubscriptionWithoutTenantIdBeforeConversationLookup() throws Exception {
        ConversationRepository conversationRepository = mock(ConversationRepository.class);
        TakeoverWebSocketHandler handler = new TakeoverWebSocketHandler(
                new ObjectMapper(),
                conversationRepository,
                mock(NotificationWebSocketHandler.class),
                mock(RedisTemplate.class));
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("s-no-tenant");
        when(session.getAttributes()).thenReturn(new HashMap<>());

        handler.handleTextMessage(session, new TextMessage("42"));

        verify(conversationRepository, never()).findById(any());
        verify(session).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void blocksCrossTenantDeliveryInSendToConversationLocal() throws Exception {
        ConversationRepository conversationRepository = mock(ConversationRepository.class);
        Conversation conversation = new Conversation();
        conversation.setId(42L);
        conversation.setTenantId(1L);
        when(conversationRepository.findById(42L)).thenReturn(Optional.of(conversation));

        TakeoverWebSocketHandler handler = new TakeoverWebSocketHandler(
                new ObjectMapper(),
                conversationRepository,
                mock(NotificationWebSocketHandler.class),
                mock(RedisTemplate.class));

        WebSocketSession validSession = mock(WebSocketSession.class);
        when(validSession.getId()).thenReturn("s-1");
        when(validSession.isOpen()).thenReturn(true);
        when(validSession.getAttributes()).thenReturn(new HashMap<>(Map.of("tenantId", 1L)));

        handler.handleTextMessage(validSession, new TextMessage("42"));
        // Simulate corrupted/changed session tenant attribute before delivery
        when(validSession.getAttributes()).thenReturn(new HashMap<>(Map.of("tenantId", 2L)));

        handler.sendToConversationLocal("42", new TakeoverMessage("m1", "42", "agent", "secret", 1L));

        verify(validSession, never()).sendMessage(any());
    }
}
