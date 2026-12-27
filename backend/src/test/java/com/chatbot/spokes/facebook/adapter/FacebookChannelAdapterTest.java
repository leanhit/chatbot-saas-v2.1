package com.chatbot.spokes.facebook.adapter;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.messenger.dto.InboundChannelMessage;
import com.chatbot.core.message.messenger.dto.OutboundChannelMessage;
import com.chatbot.core.message.messenger.dto.SendChannelMessageRequest;
import com.chatbot.spokes.facebook.webhook.dto.FacebookKafkaEvent;
import com.chatbot.spokes.facebook.webhook.dto.WebhookRequest;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FacebookChannelAdapterTest {

    private final FacebookChannelAdapter adapter =
            new FacebookChannelAdapter(null, null, null);

    private FacebookKafkaEvent eventWith(WebhookRequest.Messaging messaging) {
        return FacebookKafkaEvent.builder()
                .tenantId(7L)
                .pageId("page-1")
                .senderId("psid-1")
                .messaging(messaging)
                .build();
    }

    private WebhookRequest.Messaging textMessaging(String mid, String text, Boolean isEcho) {
        WebhookRequest.Messaging messaging = new WebhookRequest.Messaging();
        WebhookRequest.Sender sender = new WebhookRequest.Sender();
        sender.setId("psid-1");
        messaging.setSender(sender);
        WebhookRequest.Message message = new WebhookRequest.Message();
        message.setMid(mid);
        message.setText(text);
        message.setIsEcho(isEcho);
        messaging.setMessage(message);
        messaging.setTimestamp(1700000000000L);
        return messaging;
    }

    @Test
    void getChannelReturnsFacebook() {
        assertEquals(Channel.FACEBOOK, adapter.getChannel());
    }

    @Test
    void normalizeInboundMapsTextMessage() {
        InboundChannelMessage result = adapter.normalizeInbound(
                eventWith(textMessaging("mid-1", "Hello", false)));

        assertEquals(Channel.FACEBOOK, result.channel());
        assertEquals("psid-1", result.externalUserId());
        assertEquals("mid-1", result.externalMessageId());
        assertEquals(InboundChannelMessage.SenderType.USER, result.senderType());
        assertEquals("Hello", result.content());
        assertEquals("TEXT", result.messageType());
        assertEquals(1700000000000L, result.timestamp());
        assertEquals("page-1", result.metadata().get("pageId"));
        assertEquals(7L, result.metadata().get("tenantId"));
    }

    @Test
    void normalizeInboundMarksEchoAsEcho() {
        InboundChannelMessage result = adapter.normalizeInbound(
                eventWith(textMessaging("mid-2", "page reply", true)));

        assertEquals(InboundChannelMessage.SenderType.ECHO, result.senderType());
    }

    @Test
    void normalizeInboundMapsPostback() {
        WebhookRequest.Messaging messaging = new WebhookRequest.Messaging();
        WebhookRequest.Postback postback = new WebhookRequest.Postback();
        postback.setPayload("GET_STARTED");
        postback.setTitle("Get Started");
        messaging.setPostback(postback);

        InboundChannelMessage result = adapter.normalizeInbound(eventWith(messaging));

        assertEquals("POSTBACK", result.messageType());
        assertEquals("GET_STARTED", result.content());
    }

    @Test
    void normalizeInboundReturnsNullForDeliveryReadReaction() {
        WebhookRequest.Messaging messaging = new WebhookRequest.Messaging();
        WebhookRequest.Delivery delivery = new WebhookRequest.Delivery();
        messaging.setDelivery(delivery);

        assertNull(adapter.normalizeInbound(eventWith(messaging)));
    }

    @Test
    void normalizeInboundReturnsNullForWrongPayloadType() {
        assertNull(adapter.normalizeInbound("not-an-event"));
        assertNull(adapter.normalizeInbound(null));
    }

    @Test
    void normalizeOutboundMapsRequest() {
        UUID connectionId = UUID.randomUUID();
        SendChannelMessageRequest request = new SendChannelMessageRequest(
                connectionId, "psid-1", "Reply", "QUICK_REPLY",
                "request-123", Map.of("quickReplies", java.util.List.of(
                        Map.of("content_type", "text", "title", "Yes"))));

        OutboundChannelMessage result = adapter.normalizeOutbound(request);

        assertEquals(connectionId, result.connectionId());
        assertEquals("psid-1", result.externalUserId());
        assertEquals("Reply", result.content());
        assertEquals("QUICK_REPLY", result.messageType());
        assertEquals("request-123", result.idempotencyKey());
        assertEquals(request.metadata(), result.metadata());
    }

    @Test
    void normalizeOutboundReturnsNullForNullRequest() {
        assertNull(adapter.normalizeOutbound(null));
    }
}
