package com.chatbot.core.webchat.service;

import com.chatbot.core.message.store.takeover.service.TakeoverService;
import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.service.ConversationService;
import com.chatbot.core.message.store.service.MessageService;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.webchat.dto.WebChatMessageRequest;
import com.chatbot.core.webchat.mapper.WebChatMapper;
import com.chatbot.core.webchat.model.WebWidgetConnection;
import com.chatbot.core.webchat.repository.WebWidgetConnectionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebChatServiceBotRoutingTest {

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
    void processesTenantBotWithoutPassingSyntheticOwnerId() {
        UUID connectionId = UUID.randomUUID();
        UUID botId = UUID.randomUUID();
        WebWidgetConnection connection = mock(WebWidgetConnection.class);
        Conversation conversation = mock(Conversation.class);
        Message visitorMessage = mock(Message.class);
        Message botMessage = mock(Message.class);
        when(connection.getId()).thenReturn(connectionId);
        when(connection.getTenantId()).thenReturn(7L);
        when(connection.getBotId()).thenReturn(botId.toString());
        when(conversationService.findOrCreate(connectionId, "visitor", Channel.WEB))
                .thenReturn(conversation);
        when(conversation.getId()).thenReturn(12L);
        when(conversation.getIsTakenOverByAgent()).thenReturn(false);
        when(messageService.saveMessage(eq(12L), eq("user"), eq("hello"), eq("TEXT"), anyMap()))
                .thenReturn(visitorMessage);
        when(messageService.saveMessage(eq(12L), eq("bot"), eq("hello back"), eq("TEXT"), isNull()))
                .thenReturn(botMessage);
        when(visitorMessage.getId()).thenReturn(21L);
        when(botMessage.getId()).thenReturn(22L);
        when(pennyBotManager.processMessage(botId, "hello", "visitor", false))
                .thenReturn("hello back");

        WebChatService service = new WebChatService(
                connectionRepository,
                conversationService,
                messageService,
                messageRepository,
                pennyBotManager,
                takeoverService,
                webChatMapper,
                rateLimiter);

        service.handleVisitorMessage(connection, new WebChatMessageRequest("visitor", "hello", null, null));

        verify(pennyBotManager).processMessage(botId, "hello", "visitor", false);
        verify(pennyBotManager, never()).processMessage(botId, "hello", "visitor", "tenant-7", false);
    }
}
