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
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacebookEventProcessorReadDeliveryTest {

    private static final long TENANT_ID = 731_004L;
    private static final String PAGE_ID = "page-read-delivery-test";
    private static final String USER_ID = "user-read-delivery-test";

    @Test
    void deliveryEventSetsDeliveryTimeOnMatchingMessage() {
        UUID connectionId = UUID.randomUUID();
        FacebookConnection connection = activeConnection(connectionId);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        MessageRepository messageRepository = mock(MessageRepository.class);
        ConversationService conversationService = mock(ConversationService.class);
        Message outboundMessage = Message.builder()
                .id(91L)
                .tenantId(TENANT_ID)
                .externalMessageId("provider-message-1")
                .sender("bot")
                .build();

        when(connectionRepository.findByTenantIdAndPageId(TENANT_ID, PAGE_ID))
                .thenReturn(Optional.of(connection));
        when(messageRepository.findByExternalMessageIdAndTenantId(
                "provider-message-1", TENANT_ID))
                .thenReturn(Optional.of(outboundMessage));

        long watermark = Instant.parse("2026-12-21T10:00:00Z").toEpochMilli();
        WebhookRequest.Delivery delivery = new WebhookRequest.Delivery();
        delivery.setMids(List.of("provider-message-1"));
        delivery.setWatermark(watermark);
        WebhookRequest.Messaging messaging = new WebhookRequest.Messaging();
        messaging.setDelivery(delivery);

        processor(connectionRepository, conversationService, messageRepository)
                .processEvent(event(messaging));

        assertEquals(
                LocalDateTime.ofInstant(Instant.ofEpochMilli(watermark), ZoneOffset.UTC),
                outboundMessage.getDeliveredAt());
        verify(messageRepository).save(outboundMessage);
    }

    @Test
    void readEventUpdatesOnlyOutboundMessagesSentBeforeWatermark() {
        UUID connectionId = UUID.randomUUID();
        long conversationId = 92L;
        FacebookConnection connection = activeConnection(connectionId);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        MessageRepository messageRepository = mock(MessageRepository.class);
        ConversationService conversationService = mock(ConversationService.class);

        Conversation conversation = Conversation.builder()
                .id(conversationId)
                .connectionId(connectionId)
                .externalUserId(USER_ID)
                .build();
        when(connectionRepository.findByTenantIdAndPageId(TENANT_ID, PAGE_ID))
                .thenReturn(Optional.of(connection));
        when(conversationService.findByConnectionIdAndExternalUserId(connectionId, USER_ID))
                .thenReturn(Optional.of(conversation));

        long watermark = Instant.parse("2026-12-21T10:00:00Z").toEpochMilli();
        LocalDateTime readAt =
                LocalDateTime.ofInstant(Instant.ofEpochMilli(watermark), ZoneOffset.UTC);
        Message earlierBotMessage = message(1L, "bot", readAt.minusMinutes(1));
        Message laterBotMessage = message(2L, "bot", readAt.plusSeconds(1));
        Message earlierUserMessage = message(3L, "user", readAt.minusMinutes(1));
        when(messageRepository.findByConversationIdAndTenantId(conversationId, TENANT_ID))
                .thenReturn(List.of(earlierBotMessage, laterBotMessage, earlierUserMessage));

        WebhookRequest.Read read = new WebhookRequest.Read();
        read.setWatermark(watermark);
        WebhookRequest.Messaging messaging = new WebhookRequest.Messaging();
        messaging.setRead(read);

        processor(connectionRepository, conversationService, messageRepository)
                .processEvent(event(messaging));

        assertEquals(readAt, earlierBotMessage.getReadAt());
        assertNull(laterBotMessage.getReadAt());
        assertNull(earlierUserMessage.getReadAt());
        verify(messageRepository).saveAll(List.of(
                earlierBotMessage, laterBotMessage, earlierUserMessage));
    }

    private FacebookEventProcessor processor(
            FacebookConnectionRepository connectionRepository,
            ConversationService conversationService,
            MessageRepository messageRepository) {
        return new FacebookEventProcessor(
                connectionRepository,
                new FacebookMetricsService(new SimpleMeterRegistry()),
                mock(PennyBotManager.class),
                mock(FacebookOutboundService.class),
                conversationService,
                mock(MessageService.class),
                mock(TakeoverService.class),
                mock(AIEscalationService.class),
                mock(ErrorWorkflow.class),
                mock(ConversationEndWorkflow.class),
                mock(FacebookInboundDedupRepository.class),
                messageRepository);
    }

    private FacebookConnection activeConnection(UUID connectionId) {
        FacebookConnection connection = new FacebookConnection();
        connection.setId(connectionId);
        connection.setTenantId(TENANT_ID);
        connection.setPageId(PAGE_ID);
        connection.setEnabled(true);
        connection.setActive(true);
        return connection;
    }

    private FacebookKafkaEvent event(WebhookRequest.Messaging messaging) {
        return FacebookKafkaEvent.builder()
                .tenantId(TENANT_ID)
                .pageId(PAGE_ID)
                .senderId(USER_ID)
                .messaging(messaging)
                .build();
    }

    private Message message(Long id, String sender, LocalDateTime sentAt) {
        return Message.builder()
                .id(id)
                .tenantId(TENANT_ID)
                .sender(sender)
                .sentTime(sentAt)
                .build();
    }
}
