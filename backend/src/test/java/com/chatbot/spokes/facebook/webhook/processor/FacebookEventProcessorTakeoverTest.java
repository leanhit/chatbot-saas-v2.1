package com.chatbot.spokes.facebook.webhook.processor;

import com.chatbot.core.message.store.takeover.service.TakeoverService;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.service.AIEscalationService;
import com.chatbot.core.message.store.service.ConversationEndWorkflow;
import com.chatbot.core.message.store.service.ConversationService;
import com.chatbot.core.message.store.service.ErrorWorkflow;
import com.chatbot.core.message.store.service.MessageService;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.outbound.service.FacebookOutboundService;
import com.chatbot.spokes.facebook.webhook.dto.FacebookKafkaEvent;
import com.chatbot.spokes.facebook.webhook.dto.WebhookRequest;
import com.chatbot.spokes.facebook.webhook.repository.FacebookInboundDedupRepository;
import com.chatbot.spokes.facebook.webhook.model.FacebookMessageType;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FacebookEventProcessorTakeoverTest {

    @Test
    void agentTakeoverPersistsInboundMessageButSkipsBotAndOutbound() {
        long tenantId = 731_004L;
        String pageId = "page-takeover-test";
        String senderId = "user-takeover-test";
        String mid = "mid-takeover-test";
        UUID connectionId = UUID.randomUUID();
        long conversationId = 731_005L;

        FacebookConnection connection = new FacebookConnection();
        connection.setId(connectionId);
        connection.setTenantId(tenantId);
        connection.setPageId(pageId);
        connection.setEnabled(true);
        connection.setActive(true);

        Conversation conversation = Conversation.builder()
                .id(conversationId)
                .connectionId(connectionId)
                .externalUserId(senderId)
                .isTakenOverByAgent(true)
                .build();

        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        FacebookInboundDedupRepository dedupRepository =
                mock(FacebookInboundDedupRepository.class);
        ConversationService conversationService = mock(ConversationService.class);
        MessageService messageService = mock(MessageService.class);
        PennyBotManager pennyBotManager = mock(PennyBotManager.class);
        FacebookOutboundService outboundService = mock(FacebookOutboundService.class);
        TakeoverService takeoverService = mock(TakeoverService.class);

        when(connectionRepository.findByTenantIdAndPageId(tenantId, pageId))
                .thenReturn(Optional.of(connection));
        when(dedupRepository.claimForProcessing(
                any(), eq(tenantId), eq(pageId), eq(mid), any(), any(), any()))
                .thenReturn(1);
        when(conversationService.findByConnectionIdAndExternalUserId(connectionId, senderId))
                .thenReturn(Optional.of(conversation));
        when(messageService.saveMessage(
                eq(conversationId), eq("user"), eq("Hello"), eq(FacebookMessageType.TEXT.name()),
                anyMap()))
                .thenReturn(Message.builder().id(91001L).build());

        FacebookEventProcessor processor = new FacebookEventProcessor(
                connectionRepository,
                new FacebookMetricsService(new SimpleMeterRegistry()),
                pennyBotManager,
                outboundService,
                conversationService,
                messageService,
                takeoverService,
                mock(AIEscalationService.class),
                mock(ErrorWorkflow.class),
                mock(ConversationEndWorkflow.class),
                dedupRepository,
                mock(MessageRepository.class));

        WebhookRequest.Message message = new WebhookRequest.Message();
        message.setMid(mid);
        message.setText("Hello");
        WebhookRequest.Messaging messaging = new WebhookRequest.Messaging();
        messaging.setMessage(message);
        FacebookKafkaEvent event = FacebookKafkaEvent.builder()
                .tenantId(tenantId)
                .pageId(pageId)
                .senderId(senderId)
                .messaging(messaging)
                .build();

        processor.processEvent(event);

        verify(messageService).saveMessage(
                eq(conversationId), eq("user"), eq("Hello"),
                eq(FacebookMessageType.TEXT.name()), anyMap());
        verify(messageService, never()).saveMessage(
                anyLong(), eq("bot"), anyString(), anyString(), isNull());
        verifyNoInteractions(pennyBotManager, outboundService);
        verify(takeoverService).saveMessage(any());
        verify(takeoverService, times(1)).sendToConversation(any());
        verify(dedupRepository).markProcessed(
                eq(tenantId), eq(pageId), eq(mid), any(UUID.class), any());
    }
}
