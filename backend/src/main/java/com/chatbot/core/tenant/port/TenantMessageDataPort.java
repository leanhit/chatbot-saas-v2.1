package com.chatbot.core.tenant.port;

import java.time.LocalDateTime;
import java.util.List;

public interface TenantMessageDataPort {

    int deleteMessagesByTenantId(Long tenantId);

    int deleteConversationsByTenantId(Long tenantId);

    int purgeSoftDeletedConversationsBefore(LocalDateTime cutoff);

    int purgeSoftDeletedMessagesBefore(LocalDateTime cutoff);

    void cleanupTenantData(Long tenantId);

    List<ConversationExportData> findConversationsByTenantId(Long tenantId);

    List<MessageExportData> findMessagesByConversationIdsAndTenantId(
            List<Long> conversationIds, Long tenantId);

    record ConversationExportData(
            Long id,
            String externalUserId,
            String userName,
            String status,
            String channel,
            Long agentAssignedId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime resolutionTime) {}

    record MessageExportData(
            Long id,
            Long conversationId,
            String sender,
            String content,
            String messageType,
            LocalDateTime createdAt) {}
}
