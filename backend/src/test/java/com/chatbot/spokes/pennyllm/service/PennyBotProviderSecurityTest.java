package com.chatbot.spokes.pennyllm.service;

import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.service.LLMClient;
import com.chatbot.core.penny.kb.KnowledgeBaseSearchService;
import com.chatbot.core.penny.service.AiUsageLogService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.facebook.service.FacebookConnectionQueryService;
import com.chatbot.spokes.pennyllm.config.DefaultMessageConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PennyBotProviderSecurityTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void llmHistoryLookupIsScopedToCurrentTenant() {
        ConversationRepository conversationRepository = mock(ConversationRepository.class);
        LLMClient llmClient = mock(LLMClient.class);
        when(llmClient.isEnabled()).thenReturn(true);
        when(llmClient.sendPromptWithHistory(anyString(), anyList(), anyString())).thenReturn("ok");
        when(conversationRepository.findByExternalUserIdAndTenantId("guest-1", 7L)).thenReturn(List.of());

        PennyBotProviderService service = new PennyBotProviderService(
                mock(DefaultMessageConfig.class),
                conversationRepository,
                mock(MessageRepository.class),
                mock(FacebookConnectionQueryService.class),
                llmClient,
                mock(KnowledgeBaseSearchService.class),
                mock(OrderLookupService.class),
                mock(AiUsageLogService.class));

        TenantContext.setTenantId(7L);
        service.sendMessage("bot-1", "guest-1", "kiểm tra giá sản phẩm");

        verify(conversationRepository).findByExternalUserIdAndTenantId("guest-1", 7L);
        verify(conversationRepository, never()).findByExternalUserId(any());
    }

    @Test
    void orderLookupDoesNotFabricateShippingStatusForUnknownOrder() {
        var repo = mock(com.chatbot.core.payment.transaction.repository.SimplePaymentRepository.class);
        when(repo.findByReferenceCodeAndTenantId("GH12345", 7L)).thenReturn(java.util.Optional.empty());

        OrderLookupService service = new OrderLookupService(repo);
        String result = service.searchOrderContextIfRequested("kiểm tra đơn GH12345", 7L);

        assertNotNull(result);
        assertTrue(result.contains("Không tìm thấy đơn hàng"));
        assertFalse(result.contains("Giao Hàng Nhanh"));
    }
}
