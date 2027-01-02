package com.chatbot.core.message.store.controller;

import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.kernel.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TenantPublicApiControllerTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void normalizesNegativePageAndZeroSize() {
        ConversationRepository conversationRepository = mock(ConversationRepository.class);
        MessageRepository messageRepository = mock(MessageRepository.class);
        TenantPublicApiController controller =
                new TenantPublicApiController(conversationRepository, messageRepository);
        TenantContext.setTenantId(7L);
        when(conversationRepository.findAllByTenantIdOrderByUpdatedAtDesc(
                eq(7L), any(Pageable.class))).thenReturn(new PageImpl<>(List.<Conversation>of()));

        controller.listConversations(-1, 0, null);

        verify(conversationRepository).findAllByTenantIdOrderByUpdatedAtDesc(
                eq(7L), org.mockito.ArgumentMatchers.argThat(
                        pageable -> pageable.getPageNumber() == 0 && pageable.getPageSize() == 1));
    }
}
