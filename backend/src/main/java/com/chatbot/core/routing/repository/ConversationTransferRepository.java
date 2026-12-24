package com.chatbot.core.routing.repository;

import com.chatbot.core.routing.model.ConversationTransfer;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

@Repository
public interface ConversationTransferRepository extends JpaRepository<ConversationTransfer, Long> {

    List<ConversationTransfer> findByTenantId(Long tenantId);

    List<ConversationTransfer> findByTenantId(Long tenantId, Pageable pageable);

    List<ConversationTransfer> findByTenantIdAndConversationIdOrderByCreatedAtDesc(Long tenantId, Long conversationId);

    List<ConversationTransfer> findByTenantIdAndFromAgentIdOrderByCreatedAtDesc(Long tenantId, Long fromAgentId);

    List<ConversationTransfer> findByTenantIdAndToAgentIdOrderByCreatedAtDesc(Long tenantId, Long toAgentId);

    List<ConversationTransfer> findByTenantIdAndStatusOrderByCreatedAtDesc(Long tenantId, String status);

    Optional<ConversationTransfer> findByTenantIdAndConversationIdAndStatus(Long tenantId, Long conversationId, String status);

    Optional<ConversationTransfer> findByIdAndTenantId(Long id, Long tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM ConversationTransfer t WHERE t.id = :id AND t.tenantId = :tenantId")
    Optional<ConversationTransfer> findByIdAndTenantIdWithLock(
            @Param("id") Long id,
            @Param("tenantId") Long tenantId);

    long countByTenantIdAndStatus(Long tenantId, String status);
}
