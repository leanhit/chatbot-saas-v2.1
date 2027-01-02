package com.chatbot.spokes.webchat.adapter;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.webchat.dto.WebChatMessageRequest;
import com.chatbot.core.message.messenger.dto.InboundChannelMessage;
import com.chatbot.core.message.messenger.dto.OutboundChannelMessage;
import com.chatbot.core.message.messenger.dto.SendChannelMessageRequest;
import com.chatbot.core.webchat.repository.WebWidgetConnectionRepository;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class WebChannelAdapterTest {

    private final WebWidgetConnectionRepository connectionRepository = mock(WebWidgetConnectionRepository.class);
    private final WebChannelAdapter adapter = new WebChannelAdapter(connectionRepository);

    @Test
    void getChannelReturnsWeb() {
        assertEquals(Channel.WEB, adapter.getChannel());
    }

    @Test
    void supportsConnectionWhenRepositoryContainsIt() {
        UUID connectionId = UUID.randomUUID();
        when(connectionRepository.existsById(connectionId)).thenReturn(true);

        assertTrue(adapter.supportsConnection(connectionId));
    }

    @Test
    void doesNotLookUpNullConnectionId() {
        assertFalse(adapter.supportsConnection(null));

        verifyNoInteractions(connectionRepository);
    }

    @Test
    void normalizeInboundMapsVisitorMessage() {
        WebChatMessageRequest request = new WebChatMessageRequest(
                "visitor-1", "Xin chào", "An", "client-msg-1");

        InboundChannelMessage result = adapter.normalizeInbound(request);

        assertEquals(Channel.WEB, result.channel());
        assertEquals("visitor-1", result.externalUserId());
        assertEquals("client-msg-1", result.externalMessageId());
        assertEquals(InboundChannelMessage.SenderType.USER, result.senderType());
        assertEquals("Xin chào", result.content());
        assertEquals("TEXT", result.messageType());
        assertEquals("An", result.metadata().get("visitorName"));
    }

    @Test
    void normalizeInboundReturnsNullForWrongPayloadType() {
        assertNull(adapter.normalizeInbound("not-a-request"));
        assertNull(adapter.normalizeInbound(null));
    }

    @Test
    void normalizeInboundHandlesNullVisitorName() {
        WebChatMessageRequest request = new WebChatMessageRequest(
                "visitor-2", "Hi", null, null);

        InboundChannelMessage result = adapter.normalizeInbound(request);

        assertEquals("", result.metadata().get("visitorName"));
        assertNull(result.externalMessageId());
    }

    @Test
    void normalizeOutboundMapsRequestAndDefaultsMessageType() {
        UUID connectionId = UUID.randomUUID();
        SendChannelMessageRequest request = new SendChannelMessageRequest(
                connectionId, "visitor-1", "Reply text");

        OutboundChannelMessage result = adapter.normalizeOutbound(request);

        assertEquals(connectionId, result.connectionId());
        assertEquals("visitor-1", result.externalUserId());
        assertEquals("Reply text", result.content());
        assertEquals("TEXT", result.messageType());
    }

    @Test
    void normalizeOutboundKeepsExplicitMessageType() {
        SendChannelMessageRequest request = new SendChannelMessageRequest(
                UUID.randomUUID(), "visitor-1", "img", "IMAGE");

        assertEquals("IMAGE", adapter.normalizeOutbound(request).messageType());
    }

    @Test
    void normalizeOutboundReturnsNullForNullRequest() {
        assertNull(adapter.normalizeOutbound(null));
    }
}
