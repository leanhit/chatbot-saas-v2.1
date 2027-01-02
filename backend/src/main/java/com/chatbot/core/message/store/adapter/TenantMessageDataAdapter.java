package com.chatbot.core.message.store.adapter;

import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.message.store.repository.AutoAssignConfigRepository;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.repository.RoutingRuleRepository;
import com.chatbot.core.message.store.repository.SLAConfigurationRepository;
import com.chatbot.core.tenant.port.TenantMessageDataPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TenantMessageDataAdapter implements TenantMessageDataPort {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final AgentRepository agentRepository;
    private final RoutingRuleRepository routingRuleRepository;
    private final SLAConfigurationRepository slaConfigurationRepository;
    private final AutoAssignConfigRepository autoAssignConfigRepository;

    @Override
    public int deleteMessagesByTenantId(Long tenantId) {
        return messageRepository.deleteByTenantId(tenantId);
    }

    @Override
    public int deleteConversationsByTenantId(Long tenantId) {
        return conversationRepository.deleteByTenantId(tenantId);
    }

    @Override
    public int purgeSoftDeletedConversationsBefore(LocalDateTime cutoff) {
        return conversationRepository.purgeSoftDeletedBefore(cutoff);
    }

    @Override
    public int purgeSoftDeletedMessagesBefore(LocalDateTime cutoff) {
        return messageRepository.purgeSoftDeletedBefore(cutoff);
    }

    @Override
    public void cleanupTenantData(Long tenantId) {
        messageRepository.deleteByTenantId(tenantId);
        conversationRepository.deleteByTenantId(tenantId);
        agentRepository.deleteByTenantId(tenantId);
        routingRuleRepository.deleteByTenantId(tenantId);
        slaConfigurationRepository.deleteByTenantId(tenantId);
        autoAssignConfigRepository.deleteByTenantId(tenantId);
    }

    @Override
    public List<ConversationExportData> findConversationsByTenantId(Long tenantId) {
        return conversationRepository.findByTenantId(tenantId).stream()
                .map(TenantMessageDataAdapter::toExportData)
                .toList();
    }

    @Override
    public List<MessageExportData> findMessagesByConversationIdsAndTenantId(
            List<Long> conversationIds, Long tenantId) {
        return messageRepository
                .findByConversationIdInAndTenantIdOrderByConversationIdAscCreatedAtAsc(
                        conversationIds, tenantId)
                .stream()
                .map(TenantMessageDataAdapter::toExportData)
                .toList();
    }

    private static ConversationExportData toExportData(Conversation conversation) {
        return new ConversationExportData(
                conversation.getId(),
                conversation.getExternalUserId(),
                conversation.getUserName(),
                conversation.getStatus() == null ? null : conversation.getStatus().name(),
                conversation.getChannel() == null ? null : conversation.getChannel().name(),
                conversation.getAgentAssignedId(),
                conversation.getCreatedAt(),
                conversation.getUpdatedAt(),
                conversation.getResolutionTime());
    }

    private static MessageExportData toExportData(Message message) {
        return new MessageExportData(
                message.getId(),
                message.getConversationId(),
                message.getSender(),
                message.getContent(),
                message.getMessageType(),
                message.getCreatedAt());
    }
}
