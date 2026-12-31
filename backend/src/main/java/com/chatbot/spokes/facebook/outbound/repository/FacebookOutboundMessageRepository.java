package com.chatbot.spokes.facebook.outbound.repository;

import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FacebookOutboundMessageRepository
        extends JpaRepository<FacebookOutboundMessage, UUID> {

    Optional<FacebookOutboundMessage> findByTenantIdAndIdempotencyKey(
            Long tenantId, String idempotencyKey);

    List<FacebookOutboundMessage> findTop100ByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
            FacebookOutboundMessage.Status status, LocalDateTime now);

    List<FacebookOutboundMessage> findTop100ByStatusAndNextRetryAtIsNullOrderByCreatedAtAsc(
            FacebookOutboundMessage.Status status);

    @Modifying
    @Query(value = """
            UPDATE facebook_outbound_messages
            SET status = 'PROCESSING', processing_started_at = :now, updated_at = :now
            WHERE id = :id
              AND status = 'PENDING'
              AND (next_retry_at IS NULL OR next_retry_at <= :now)
            """, nativeQuery = true)
    int claimPendingMessage(@Param("id") UUID id, @Param("now") LocalDateTime now);

    @Modifying
    @Query(value = """
            UPDATE facebook_outbound_messages
            SET status = 'DLQ',
                processing_started_at = NULL,
                next_retry_at = NULL,
                last_error = 'Dispatch interrupted; provider outcome is unknown',
                updated_at = :now
            WHERE status = 'PROCESSING'
              AND processing_started_at <= :cutoff
            """, nativeQuery = true)
    int moveStaleProcessingToDlq(
            @Param("cutoff") LocalDateTime cutoff,
            @Param("now") LocalDateTime now);

    @Modifying
    @Query(value = """
            UPDATE facebook_outbound_messages
            SET status = 'FAILED',
                next_retry_at = NULL,
                last_error = 'Connection deleted',
                updated_at = :now
            WHERE connection_id = :connectionId
              AND status = 'PENDING'
            """, nativeQuery = true)
    int failPendingForConnection(
            @Param("connectionId") UUID connectionId,
            @Param("now") LocalDateTime now);
}
