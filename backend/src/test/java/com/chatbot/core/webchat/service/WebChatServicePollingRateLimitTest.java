package com.chatbot.core.webchat.service;

import com.chatbot.core.message.store.takeover.service.TakeoverService;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.service.ConversationService;
import com.chatbot.core.message.store.service.MessageService;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.webchat.mapper.WebChatMapper;
import com.chatbot.core.webchat.model.WebWidgetConnection;
import com.chatbot.core.webchat.repository.WebWidgetConnectionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebChatServicePollingRateLimitTest {

    @Mock private WebWidgetConnectionRepository connectionRepository;
    @Mock private ConversationService conversationService;
    @Mock private MessageService messageService;
    @Mock private MessageRepository messageRepository;
    @Mock private PennyBotManager pennyBotManager;
    @Mock private TakeoverService takeoverService;
    @Mock private WebChatMapper webChatMapper;
    @Mock private WebChatRateLimiter rateLimiter;

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void checksRateLimitBeforeReturningPolledMessages() {
        UUID connectionId = UUID.randomUUID();
        WebWidgetConnection connection = mock(WebWidgetConnection.class);
        when(connection.getId()).thenReturn(connectionId);
        when(connection.getTenantId()).thenReturn(7L);
        when(conversationService.findByConnectionIdAndExternalUserId(connectionId, "visitor"))
                .thenReturn(Optional.empty());

        WebChatService service = new WebChatService(
                connectionRepository,
                conversationService,
                messageService,
                messageRepository,
                pennyBotManager,
                takeoverService,
                webChatMapper,
                rateLimiter);

        assertTrue(service.getMessages(connection, "visitor", null).isEmpty());

        verify(rateLimiter).checkAndIncrement(connectionId, "visitor");
        verify(conversationService).findByConnectionIdAndExternalUserId(connectionId, "visitor");
    }
}
