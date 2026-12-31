package com.chatbot.core.message.store.service;

import com.chatbot.core.message.store.dto.ConversationResponse;
import com.chatbot.core.message.store.mapper.ConversationMapper;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.ConversationUnreadCount;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.message.messenger.ChannelMessengerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationResponseEnricherTest {

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private ChannelMessengerService channelMessengerService;

    @Test
    void enrichesPageInBatchesWithinTenantScope() {
        Conversation first = conversation(1L, 7L, 101L);
        Conversation second = conversation(2L, 7L, 202L);
        Message firstLastMessage = message(101L, 1L, "First response");
        Message secondLastMessage = message(202L, 2L, "Second response");
        when(messageRepository.findAllByIdInAndTenantId(List.of(101L, 202L), 7L))
                .thenReturn(List.of(firstLastMessage, secondLastMessage));
        when(messageRepository.findUnreadCountsByConversationIdsAndTenantId(List.of(1L, 2L), 7L))
                .thenReturn(List.of(new ConversationUnreadCount(2L, 3L)));

        Page<ConversationResponse> responsePage = enricherWithRepository().toResponsePage(
                new PageImpl<>(List.of(first, second), PageRequest.of(0, 20), 2));

        assertEquals(2, responsePage.getTotalElements());
        assertEquals("First response", responsePage.getContent().get(0).lastMessageContent());
        assertFalse(responsePage.getContent().get(0).hasUnreadMessages());
        assertEquals("Second response", responsePage.getContent().get(1).lastMessageContent());
        assertTrue(responsePage.getContent().get(1).hasUnreadMessages());
        verify(messageRepository).findAllByIdInAndTenantId(List.of(101L, 202L), 7L);
        verify(messageRepository).findUnreadCountsByConversationIdsAndTenantId(List.of(1L, 2L), 7L);
    }

    @Test
    void reportsNoUnreadMessagesAndMissingLastMessageAsEmptyValues() {
        Conversation conversation = conversation(3L, 7L, null);
        when(messageRepository.findUnreadCountsByConversationIdsAndTenantId(List.of(3L), 7L))
                .thenReturn(List.of());

        ConversationResponse response = enricherWithRepository().toResponse(conversation);

        assertNull(response.lastMessageContent());
        assertFalse(response.hasUnreadMessages());
        verify(messageRepository).findUnreadCountsByConversationIdsAndTenantId(List.of(3L), 7L);
    }

    @Test
    void rejectsConversationOutsideCurrentTenantBeforeQueryingMessages() {
        Conversation conversation = conversation(4L, 7L, 404L);

        SecurityException exception = TenantContext.executeWithTenantId(8L,
                () -> org.junit.jupiter.api.Assertions.assertThrows(
                        SecurityException.class,
                        () -> enricherWithRepository().toResponse(conversation)));

        assertEquals("Conversation belongs to another tenant", exception.getMessage());
        verifyNoInteractions(messageRepository);
    }

    private ConversationResponseEnricher enricherWithRepository() {
        return new ConversationResponseEnricher(new ConversationMapper(), messageRepository, channelMessengerService);
    }

    private Conversation conversation(Long id, Long tenantId, Long lastMessageId) {
        Conversation conversation = new Conversation();
        conversation.setId(id);
        conversation.setTenantId(tenantId);
        conversation.setLastMessageId(lastMessageId);
        return conversation;
    }

    private Message message(Long id, Long conversationId, String content) {
        Message message = new Message();
        message.setId(id);
        message.setConversationId(conversationId);
        message.setTenantId(7L);
        message.setContent(content);
        return message;
    }
}
