package com.chatbot.spokes.facebook.outbound.service;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.message.messenger.dto.OutboundChannelMessage;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import com.chatbot.spokes.facebook.outbound.repository.FacebookOutboundMessageRepository;
import com.chatbot.spokes.facebook.token.service.FacebookTokenManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class FacebookOutboundPayloadTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void imagePayloadIsMappedToGraphAttachment() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));
        Map<?, ?> payload = (Map<?, ?>) ReflectionTestUtils.invokeMethod(service, "buildGraphPayload",
                FacebookOutboundMessage.builder()
                        .id(UUID.randomUUID())
                        .messageType("IMAGE")
                        .recipientPsid("psid-1")
                        .build(),
                Map.of("url", "https://example.com/a.png"));
        assertNotNull(payload);
        assertTrue(payload.get("message").toString().contains("attachment"));
    }

    @Test
    void templatePayloadIsMappedToGenericTemplateAttachment() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));
        Map<?, ?> payload = (Map<?, ?>) ReflectionTestUtils.invokeMethod(
                service, "buildGraphPayload",
                FacebookOutboundMessage.builder()
                        .id(UUID.randomUUID())
                        .messageType("TEMPLATE")
                        .recipientPsid("psid-1")
                        .build(),
                Map.of("template", Map.of(
                        "template_type", "button",
                        "text", "Choose")));

        assertNotNull(payload);
        assertTrue(payload.get("message").toString().contains("template"));
    }

    @Test
    void listTemplateIsMappedWithValidatedElements() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));

        Map<?, ?> payload = (Map<?, ?>) ReflectionTestUtils.invokeMethod(
                service, "buildGraphPayload",
                FacebookOutboundMessage.builder()
                        .messageType("LIST")
                        .recipientPsid("psid-1")
                        .build(),
                Map.of("template", Map.of(
                        "template_type", "list",
                        "top_element_style", "large",
                        "elements", java.util.List.of(
                                Map.of("title", "Item"),
                                Map.of("title", "Second item")))));

        assertTrue(payload.get("message").toString().contains("template"));
    }

    @Test
    void productTemplateIsMappedWithValidatedElements() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));

        Map<?, ?> payload = (Map<?, ?>) ReflectionTestUtils.invokeMethod(
                service, "buildGraphPayload",
                FacebookOutboundMessage.builder()
                        .messageType("PRODUCT_TEMPLATE")
                        .recipientPsid("psid-1")
                        .build(),
                Map.of("template", Map.of(
                        "template_type", "product",
                        "elements", java.util.List.of(
                                Map.of("retailer_id", "sku-123")))));

        assertTrue(payload.get("message").toString().contains("template"));
    }

    @Test
    void listTemplateRejectsEmptyElements() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));

        assertThrows(IllegalArgumentException.class, () ->
                ReflectionTestUtils.invokeMethod(
                        service, "buildGraphPayload",
                        FacebookOutboundMessage.builder()
                                .messageType("LIST")
                                .recipientPsid("psid-1")
                                .build(),
                        Map.of("template", Map.of(
                                "template_type", "list",
                                "elements", java.util.List.of()))));
    }

    @Test
    void textPayloadIncludesQuickReplies() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));
        Map<?, ?> payload = (Map<?, ?>) ReflectionTestUtils.invokeMethod(
                service, "buildGraphPayload",
                FacebookOutboundMessage.builder()
                        .id(UUID.randomUUID())
                        .messageType("TEXT")
                        .recipientPsid("psid-1")
                        .build(),
                Map.of("text", "Hello",
                        "quickReplies", java.util.List.of(
                                Map.of("content_type", "text", "title", "Yes"))));

        assertNotNull(payload);
        assertTrue(payload.get("message").toString().contains("quick_replies"));
    }

    @Test
    void quickReplyTypeMapsToTextMessageWithQuickReplies() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));
        Map<?, ?> payload = (Map<?, ?>) ReflectionTestUtils.invokeMethod(
                service, "buildGraphPayload",
                FacebookOutboundMessage.builder()
                        .id(UUID.randomUUID())
                        .messageType("QUICK_REPLY")
                        .recipientPsid("psid-1")
                        .build(),
                Map.of("text", "Choose", "quickReplies", java.util.List.of(
                        Map.of("content_type", "text", "title", "Yes"))));

        assertNotNull(payload);
        assertTrue(payload.get("message").toString().contains("quick_replies"));
        assertFalse(payload.get("message").toString().contains("attachment"));
    }

    @Test
    void unsupportedMessageTypeIsRejectedInsteadOfFallingBackToText() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));

        assertThrows(IllegalArgumentException.class, () ->
                ReflectionTestUtils.invokeMethod(
                        service, "buildGraphPayload",
                        FacebookOutboundMessage.builder()
                                .messageType("PRODUCT")
                                .recipientPsid("psid-1")
                                .build(),
                        Map.of("text", "must not be sent as text")));
    }

    @Test
    void textMessageRequiresNonBlankContent() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));

        assertThrows(IllegalArgumentException.class, () ->
                ReflectionTestUtils.invokeMethod(
                        service, "buildGraphPayload",
                        FacebookOutboundMessage.builder()
                                .messageType("TEXT")
                                .recipientPsid("psid-1")
                                .build(),
                        Map.of("text", "  ")));
    }

    @Test
    void attachmentRequiresAbsoluteHttpUrl() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));

        assertThrows(IllegalArgumentException.class, () ->
                ReflectionTestUtils.invokeMethod(
                        service, "buildGraphPayload",
                        FacebookOutboundMessage.builder()
                                .messageType("IMAGE")
                                .recipientPsid("psid-1")
                                .build(),
                        Map.of("url", "not-a-url")));
    }

    @Test
    void quickReplyTypeRequiresAtLeastOneReply() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));

        assertThrows(IllegalArgumentException.class, () ->
                ReflectionTestUtils.invokeMethod(
                        service, "buildGraphPayload",
                        FacebookOutboundMessage.builder()
                                .messageType("QUICK_REPLY")
                                .recipientPsid("psid-1")
                                .build(),
                        Map.of("text", "Choose", "quickReplies", java.util.List.of())));
    }

    @Test
    void senderActionMapsToGraphSenderActionWithoutMessageType() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));

        Map<?, ?> payload = (Map<?, ?>) ReflectionTestUtils.invokeMethod(
                service, "buildGraphPayload",
                FacebookOutboundMessage.builder()
                        .messageType("SENDER_ACTION")
                        .recipientPsid("psid-1")
                        .build(),
                Map.of("senderAction", " TYPING_ON "));

        assertEquals(Map.of(
                "recipient", Map.of("id", "psid-1"),
                "sender_action", "typing_on"), payload);
        assertFalse(payload.containsKey("message"));
        assertFalse(payload.containsKey("messaging_type"));
    }

    @Test
    void senderActionRejectsUnknownActionsAndMessagingTags() {
        FacebookOutboundService service = new FacebookOutboundService(
                null, null, null, null, null, new ObjectMapper(), new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(), mock(FacebookTokenManager.class), new FacebookOutboundClaimService(null));
        FacebookOutboundMessage outbound = FacebookOutboundMessage.builder()
                .messageType("SENDER_ACTION")
                .recipientPsid("psid-1")
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                ReflectionTestUtils.invokeMethod(service, "buildGraphPayload", outbound,
                        Map.of("senderAction", "delete_message")));
        assertThrows(IllegalArgumentException.class, () ->
                ReflectionTestUtils.invokeMethod(service, "buildGraphPayload", outbound,
                        Map.of("senderAction", "mark_seen", "messagingTag", "ACCOUNT_UPDATE")));
    }

    @Test
    void senderActionIsSentWithoutUserMessageWindowLookup() {
        UUID connectionId = UUID.randomUUID();
        FacebookOutboundMessageRepository outboundRepository =
                mock(FacebookOutboundMessageRepository.class);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        MessageRepository messageRepository = mock(MessageRepository.class);
        FacebookConnection connection = new FacebookConnection();
        connection.setTenantId(7L);
        connection.setActive(true);
        connection.setPageAccessToken("test-token");
        when(connectionRepository.findById(connectionId)).thenReturn(Optional.of(connection));
        when(outboundRepository.claimPendingMessage(
                any(UUID.class), any(LocalDateTime.class))).thenReturn(1);
        when(outboundRepository.save(any(FacebookOutboundMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExchangeFunction exchangeFunction = request -> Mono.just(
                ClientResponse.create(HttpStatus.OK)
                        .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .body("{\"recipient_id\":\"psid-1\"}")
                        .build());
        FacebookOutboundService service = new FacebookOutboundService(
                outboundRepository,
                connectionRepository,
                messageRepository,
                mock(FacebookMetricsService.class),
                WebClient.builder().exchangeFunction(exchangeFunction).build(),
                new ObjectMapper(),
                new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(),
                mock(FacebookTokenManager.class), new FacebookOutboundClaimService(outboundRepository));
        FacebookOutboundMessage outbound = FacebookOutboundMessage.builder()
                .id(UUID.randomUUID())
                .tenantId(7L)
                .connectionId(connectionId)
                .recipientPsid("psid-1")
                .payload("{\"senderAction\":\"typing_on\"}")
                .messageType("SENDER_ACTION")
                .status(FacebookOutboundMessage.Status.PENDING)
                .attempts(0)
                .build();

        FacebookOutboundMessage result = service.sendNow(outbound);

        assertEquals(FacebookOutboundMessage.Status.SENT, result.getStatus());
        verifyNoInteractions(messageRepository);
    }

    @Test
    void enqueueRejectsInvalidSenderActionBeforePersistence() {
        TenantContext.setTenantId(7L);
        FacebookOutboundMessageRepository outboundRepository =
                mock(FacebookOutboundMessageRepository.class);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        when(outboundRepository.findByTenantIdAndIdempotencyKey(7L, "operation-4"))
                .thenReturn(Optional.empty());
        FacebookOutboundService service = new FacebookOutboundService(
                outboundRepository,
                connectionRepository,
                null,
                mock(FacebookMetricsService.class),
                null,
                new ObjectMapper(),
                new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(),
                mock(FacebookTokenManager.class), new FacebookOutboundClaimService(outboundRepository));

        OutboundChannelMessage message = new OutboundChannelMessage(
                UUID.randomUUID(), "psid-1", null, "SENDER_ACTION",
                "operation-4", Map.of("senderAction", "delete_message"));

        assertThrows(IllegalArgumentException.class, () -> service.enqueue(message, null));
        verify(outboundRepository, never()).save(any(FacebookOutboundMessage.class));
        verifyNoInteractions(connectionRepository);
    }

    @Test
    void enqueueRejectsUnsupportedTypeBeforeSavingOrLoadingConnection() {
        TenantContext.setTenantId(7L);
        FacebookOutboundMessageRepository outboundRepository =
                mock(FacebookOutboundMessageRepository.class);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        when(outboundRepository.findByTenantIdAndIdempotencyKey(7L, "operation-1"))
                .thenReturn(Optional.empty());
        FacebookOutboundService service = new FacebookOutboundService(
                outboundRepository,
                connectionRepository,
                null,
                mock(FacebookMetricsService.class),
                null,
                new ObjectMapper(),
                new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(),
                mock(FacebookTokenManager.class), new FacebookOutboundClaimService(outboundRepository));

        OutboundChannelMessage message = new OutboundChannelMessage(
                UUID.randomUUID(), "psid-1", "do not downgrade", "PRODUCT",
                "operation-1", Map.of());

        assertThrows(IllegalArgumentException.class, () -> service.enqueue(message, null));

        verify(outboundRepository, never()).save(any(FacebookOutboundMessage.class));
        verifyNoInteractions(connectionRepository);
    }

    @Test
    void enqueueRejectsUnsupportedMessagingTagBeforeSaving() {
        TenantContext.setTenantId(7L);
        FacebookOutboundMessageRepository outboundRepository =
                mock(FacebookOutboundMessageRepository.class);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        when(outboundRepository.findByTenantIdAndIdempotencyKey(7L, "operation-3"))
                .thenReturn(Optional.empty());
        FacebookOutboundService service = new FacebookOutboundService(
                outboundRepository,
                connectionRepository,
                null,
                mock(FacebookMetricsService.class),
                null,
                new ObjectMapper(),
                new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(),
                mock(FacebookTokenManager.class), new FacebookOutboundClaimService(outboundRepository));

        OutboundChannelMessage message = new OutboundChannelMessage(
                UUID.randomUUID(), "psid-1", "Hello", "TEXT",
                "operation-3", Map.of("messagingTag", "UNSUPPORTED_TAG"));

        assertThrows(IllegalArgumentException.class, () -> service.enqueue(message, null));

        verify(outboundRepository, never()).save(any(FacebookOutboundMessage.class));
        verifyNoInteractions(connectionRepository);
    }

    @Test
    void enqueueRejectsMessagingTagWithoutMatchingPurpose() {
        TenantContext.setTenantId(7L);
        FacebookOutboundMessageRepository outboundRepository =
                mock(FacebookOutboundMessageRepository.class);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        when(outboundRepository.findByTenantIdAndIdempotencyKey(7L, "operation-purpose"))
                .thenReturn(Optional.empty());
        FacebookOutboundService service = new FacebookOutboundService(
                outboundRepository,
                connectionRepository,
                null,
                mock(FacebookMetricsService.class),
                null,
                new ObjectMapper(),
                new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(),
                mock(FacebookTokenManager.class), new FacebookOutboundClaimService(outboundRepository));

        OutboundChannelMessage message = new OutboundChannelMessage(
                UUID.randomUUID(), "psid-1", "Order status", "TEXT",
                "operation-purpose",
                Map.of("messagingTag", "POST_PURCHASE_UPDATE",
                        "messagingPurpose", "ACCOUNT_UPDATE"));

        assertThrows(IllegalArgumentException.class, () -> service.enqueue(message, null));
        verify(outboundRepository, never()).save(any(FacebookOutboundMessage.class));
        verifyNoInteractions(connectionRepository);
    }

    @Test
    void enqueuePersistsValidatedTextPayload() {
        TenantContext.setTenantId(7L);
        UUID connectionId = UUID.randomUUID();
        FacebookOutboundMessageRepository outboundRepository =
                mock(FacebookOutboundMessageRepository.class);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        FacebookConnection connection = new FacebookConnection();
        connection.setId(connectionId);
        connection.setTenantId(7L);
        connection.setPageId("page-1");
        connection.setActive(true);
        when(outboundRepository.findByTenantIdAndIdempotencyKey(7L, "operation-2"))
                .thenReturn(Optional.empty());
        when(connectionRepository.findById(connectionId)).thenReturn(Optional.of(connection));
        when(outboundRepository.save(any(FacebookOutboundMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        FacebookOutboundService service = new FacebookOutboundService(
                outboundRepository,
                connectionRepository,
                null,
                mock(FacebookMetricsService.class),
                null,
                new ObjectMapper(),
                new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(),
                mock(FacebookTokenManager.class), new FacebookOutboundClaimService(outboundRepository));

        FacebookOutboundMessage result = service.enqueue(
                new OutboundChannelMessage(connectionId, "psid-1", "Hello", "TEXT",
                        "operation-2", Map.of()),
                null);

        assertEquals(FacebookOutboundMessage.Status.PENDING, result.getStatus());
        assertEquals("page-1", result.getPageId());
        assertTrue(result.getPayload().contains("Hello"));
    }

    @Test
    void closedWindowFailsWithoutCallingGraphApi() {
        UUID connectionId = UUID.randomUUID();
        FacebookOutboundMessageRepository outboundRepository =
                mock(FacebookOutboundMessageRepository.class);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        MessageRepository messageRepository = mock(MessageRepository.class);
        WebClient webClient = mock(WebClient.class);
        FacebookConnection connection = new FacebookConnection();
        connection.setTenantId(7L);
        connection.setActive(true);
        when(connectionRepository.findById(connectionId))
                .thenReturn(Optional.of(connection));
        when(messageRepository.findLastUserMessageAt(
                7L, connectionId, "psid-1", Channel.FACEBOOK))
                .thenReturn(null);
        when(outboundRepository.claimPendingMessage(
                any(UUID.class), any(java.time.LocalDateTime.class)))
                .thenReturn(1);
        when(outboundRepository.save(any(FacebookOutboundMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        FacebookOutboundService service = new FacebookOutboundService(
                outboundRepository,
                connectionRepository,
                messageRepository,
                mock(FacebookMetricsService.class),
                webClient,
                new ObjectMapper(),
                new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(),
                mock(FacebookTokenManager.class), new FacebookOutboundClaimService(outboundRepository));
        FacebookOutboundMessage outbound = FacebookOutboundMessage.builder()
                .id(UUID.randomUUID())
                .tenantId(7L)
                .connectionId(connectionId)
                .recipientPsid("psid-1")
                .payload("{\"text\":\"Hello\"}")
                .messageType("TEXT")
                .status(FacebookOutboundMessage.Status.PENDING)
                .attempts(0)
                .build();

        FacebookOutboundMessage result = service.sendNow(outbound);

        assertEquals(FacebookOutboundMessage.Status.FAILED, result.getStatus());
        verify(webClient, never()).post();
    }

    @Test
    void concurrentClaimDoesNotSendTheSameMessageTwice() {
        UUID connectionId = UUID.randomUUID();
        UUID outboundId = UUID.randomUUID();
        FacebookOutboundMessageRepository outboundRepository =
                mock(FacebookOutboundMessageRepository.class);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        MessageRepository messageRepository = mock(MessageRepository.class);
        WebClient webClient = mock(WebClient.class);
        FacebookConnection connection = new FacebookConnection();
        connection.setTenantId(7L);
        connection.setActive(true);
        FacebookOutboundMessage alreadySent = FacebookOutboundMessage.builder()
                .id(outboundId)
                .status(FacebookOutboundMessage.Status.SENT)
                .build();
        when(connectionRepository.findById(connectionId))
                .thenReturn(Optional.of(connection));
        when(outboundRepository.claimPendingMessage(
                eq(outboundId), any(java.time.LocalDateTime.class)))
                .thenReturn(0);
        when(outboundRepository.findById(outboundId))
                .thenReturn(Optional.of(alreadySent));

        FacebookOutboundService service = new FacebookOutboundService(
                outboundRepository,
                connectionRepository,
                messageRepository,
                mock(FacebookMetricsService.class),
                webClient,
                new ObjectMapper(),
                new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(),
                mock(FacebookTokenManager.class), new FacebookOutboundClaimService(outboundRepository));
        FacebookOutboundMessage pending = FacebookOutboundMessage.builder()
                .id(outboundId)
                .tenantId(7L)
                .connectionId(connectionId)
                .status(FacebookOutboundMessage.Status.PENDING)
                .attempts(0)
                .build();

        FacebookOutboundMessage result = service.sendNow(pending);

        assertEquals(FacebookOutboundMessage.Status.SENT, result.getStatus());
        verify(webClient, never()).post();
        verifyNoInteractions(messageRepository);
    }

    @Test
    void retriesExplicitRateLimitRejection() {
        FacebookOutboundMessage result = sendWithGraphResponse(HttpStatus.TOO_MANY_REQUESTS);

        assertEquals(FacebookOutboundMessage.Status.PENDING, result.getStatus());
        assertNotNull(result.getNextRetryAt());
        assertNull(result.getProcessingStartedAt());
    }

    @Test
    void sendsAmbiguousProviderFailureToDlq() {
        FacebookOutboundMessage result = sendWithGraphResponse(HttpStatus.INTERNAL_SERVER_ERROR);

        assertEquals(FacebookOutboundMessage.Status.DLQ, result.getStatus());
        assertNull(result.getNextRetryAt());
        assertNull(result.getProcessingStartedAt());
    }

    private FacebookOutboundMessage sendWithGraphResponse(HttpStatus status) {
        UUID connectionId = UUID.randomUUID();
        FacebookOutboundMessageRepository outboundRepository =
                mock(FacebookOutboundMessageRepository.class);
        FacebookConnectionRepository connectionRepository =
                mock(FacebookConnectionRepository.class);
        MessageRepository messageRepository = mock(MessageRepository.class);
        FacebookConnection connection = new FacebookConnection();
        connection.setTenantId(7L);
        connection.setPageAccessToken("test-token");
        connection.setActive(true);
        when(connectionRepository.findById(connectionId))
                .thenReturn(Optional.of(connection));
        when(outboundRepository.claimPendingMessage(
                any(UUID.class), any(LocalDateTime.class)))
                .thenReturn(1);
        when(outboundRepository.save(any(FacebookOutboundMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(messageRepository.findLastUserMessageAt(
                7L, connectionId, "psid-1", Channel.FACEBOOK))
                .thenReturn(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));

        ExchangeFunction exchangeFunction = request -> Mono.just(
                ClientResponse.create(status)
                        .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .body("{\"error\":\"provider response\"}")
                        .build());
        WebClient webClient = WebClient.builder()
                .exchangeFunction(exchangeFunction)
                .build();
        FacebookOutboundService service = new FacebookOutboundService(
                outboundRepository,
                connectionRepository,
                messageRepository,
                mock(FacebookMetricsService.class),
                webClient,
                new ObjectMapper(),
                new FacebookMessagingWindowPolicy(),
                new FacebookErrorHandler(),
                mock(FacebookTokenManager.class), new FacebookOutboundClaimService(outboundRepository));
        FacebookOutboundMessage outbound = FacebookOutboundMessage.builder()
                .id(UUID.randomUUID())
                .tenantId(7L)
                .connectionId(connectionId)
                .recipientPsid("psid-1")
                .payload("{\"text\":\"Hello\"}")
                .messageType("TEXT")
                .status(FacebookOutboundMessage.Status.PENDING)
                .attempts(0)
                .build();

        return service.sendNow(outbound);
    }
}
