package com.chatbot.core.message.store.adapter;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.message.store.repository.AutoAssignConfigRepository;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.repository.RoutingRuleRepository;
import com.chatbot.core.message.store.repository.SLAConfigurationRepository;
import com.chatbot.core.tenant.port.TenantMessageDataPort.ConversationExportData;
import com.chatbot.core.tenant.port.TenantMessageDataPort.MessageExportData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantMessageDataAdapterTest {

    @Mock private ConversationRepository conversationRepository;
    @Mock private MessageRepository messageRepository;
    @Mock private AgentRepository agentRepository;
    @Mock private RoutingRuleRepository routingRuleRepository;
    @Mock private SLAConfigurationRepository slaConfigurationRepository;
    @Mock private AutoAssignConfigRepository autoAssignConfigRepository;

    @InjectMocks
    private TenantMessageDataAdapter adapter;

    @Test
    void cleanupPreservesMessageDeletionOrder() {
        adapter.cleanupTenantData(1L);

        InOrder order = inOrder(messageRepository, conversationRepository, agentRepository,
                routingRuleRepository, slaConfigurationRepository, autoAssignConfigRepository);
        order.verify(messageRepository).deleteByTenantId(1L);
        order.verify(conversationRepository).deleteByTenantId(1L);
        order.verify(agentRepository).deleteByTenantId(1L);
        order.verify(routingRuleRepository).deleteByTenantId(1L);
        order.verify(slaConfigurationRepository).deleteByTenantId(1L);
        order.verify(autoAssignConfigRepository).deleteByTenantId(1L);
    }

    @Test
    void deletionAndRetentionOperationsDelegateToMessageRepositories() {
        LocalDateTime cutoff = LocalDateTime.of(2025, 1, 2, 3, 4);
        when(messageRepository.deleteByTenantId(1L)).thenReturn(4);
        when(conversationRepository.deleteByTenantId(1L)).thenReturn(2);
        when(conversationRepository.purgeSoftDeletedBefore(cutoff)).thenReturn(3);
        when(messageRepository.purgeSoftDeletedBefore(cutoff)).thenReturn(5);

        assertEquals(4, adapter.deleteMessagesByTenantId(1L));
        assertEquals(2, adapter.deleteConversationsByTenantId(1L));
        assertEquals(3, adapter.purgeSoftDeletedConversationsBefore(cutoff));
        assertEquals(5, adapter.purgeSoftDeletedMessagesBefore(cutoff));
    }

    @Test
    void exportQueriesMapEntitiesToTenantOwnedData() {
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 2, 3, 4);
        Conversation conversation = new Conversation();
        conversation.setId(10L);
        conversation.setExternalUserId("external-1");
        conversation.setUserName("Customer");
        conversation.setStatus(ConversationStatus.OPEN);
        conversation.setChannel(Channel.WEB);
        conversation.setAgentAssignedId(20L);
        conversation.setCreatedAt(createdAt);

        Message message = new Message();
        message.setId(30L);
        message.setConversationId(10L);
        message.setSender("user");
        message.setContent("Hello");
        message.setMessageType("TEXT");
        message.setCreatedAt(createdAt);

        when(conversationRepository.findByTenantId(1L)).thenReturn(List.of(conversation));
        when(messageRepository.findByConversationIdInAndTenantIdOrderByConversationIdAscCreatedAtAsc(
                List.of(10L), 1L)).thenReturn(List.of(message));

        List<ConversationExportData> conversations = adapter.findConversationsByTenantId(1L);
        List<MessageExportData> messages =
                adapter.findMessagesByConversationIdsAndTenantId(List.of(10L), 1L);

        assertEquals(new ConversationExportData(10L, "external-1", "Customer", "OPEN", "WEB",
                20L, createdAt, null, null), conversations.get(0));
        assertEquals(new MessageExportData(30L, 10L, "user", "Hello", "TEXT", createdAt),
                messages.get(0));
    }
}
