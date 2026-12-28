package com.chatbot.spokes.facebook.webhook.processor;

import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.service.*;
import com.chatbot.core.message.store.takeover.service.TakeoverService;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.outbound.service.FacebookOutboundService;
import com.chatbot.spokes.facebook.webhook.repository.FacebookInboundDedupRepository;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FacebookInboundDedupTest {

    @Test
    void processedMidIsRejected() {
        FacebookInboundDedupRepository dedupRepository = mock(FacebookInboundDedupRepository.class);
        when(dedupRepository.claimForProcessing(
                any(), eq(7L), eq("page-1"), eq("mid-1"), any(), any(), any()))
                .thenReturn(0);

        FacebookEventProcessor processor = buildProcessor(dedupRepository);
        FacebookConnection connection = new FacebookConnection();
        connection.setTenantId(7L);
        connection.setPageId("page-1");

        assertFalse(processor.tryDedup(connection, "mid-1"));
    }

    @Test
    void firstMidIsClaimed() {
        FacebookInboundDedupRepository dedupRepository = mock(FacebookInboundDedupRepository.class);
        when(dedupRepository.claimForProcessing(
                any(), eq(7L), eq("page-1"), eq("mid-2"), any(), any(), any()))
                .thenReturn(1);

        FacebookEventProcessor processor = buildProcessor(dedupRepository);
        FacebookConnection connection = new FacebookConnection();
        connection.setTenantId(7L);
        connection.setPageId("page-1");

        assertTrue(processor.tryDedup(connection, "mid-2"));
        verify(dedupRepository).claimForProcessing(
                any(), eq(7L), eq("page-1"), eq("mid-2"), any(), any(), any());
    }

    @Test
    void onlyClaimOwnerCanMarkEventProcessed() {
        FacebookInboundDedupRepository dedupRepository = mock(FacebookInboundDedupRepository.class);
        when(dedupRepository.claimForProcessing(
                any(), eq(7L), eq("page-1"), eq("mid-3"), any(), any(), any()))
                .thenReturn(1);
        when(dedupRepository.markProcessed(
                eq(7L), eq("page-1"), eq("mid-3"), any(), any())).thenReturn(0);

        FacebookEventProcessor processor = buildProcessor(dedupRepository);
        FacebookConnection connection = new FacebookConnection();
        connection.setTenantId(7L);
        connection.setPageId("page-1");

        UUID staleToken = UUID.randomUUID();
        processor.markDedupProcessed(connection, "mid-3", staleToken);

        verify(dedupRepository).markProcessed(
                eq(7L), eq("page-1"), eq("mid-3"), eq(staleToken), any());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private FacebookEventProcessor buildProcessor(FacebookInboundDedupRepository dedupRepository) {
        return new FacebookEventProcessor(
                mock(FacebookConnectionRepository.class),
                mock(FacebookMetricsService.class),
                mock(PennyBotManager.class),
                mock(FacebookOutboundService.class),
                mock(ConversationService.class),
                mock(MessageService.class),
                mock(TakeoverService.class),
                mock(AIEscalationService.class),
                mock(ErrorWorkflow.class),
                mock(ConversationEndWorkflow.class),
                dedupRepository,
                mock(MessageRepository.class));
    }
}
