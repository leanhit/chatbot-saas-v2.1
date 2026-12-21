package com.chatbot.spokes.facebook.webhook.repository;

import com.chatbot.spokes.facebook.webhook.model.FacebookInboundDedup;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface FacebookInboundDedupRepository
        extends JpaRepository<FacebookInboundDedup, UUID> {

    Optional<FacebookInboundDedup> findByTenantIdAndPageIdAndMid(
            Long tenantId, String pageId, String mid);

    boolean existsByTenantIdAndPageIdAndMid(
            Long tenantId, String pageId, String mid);

    @Modifying
    @Transactional(transactionManager = "spokesTransactionManager")
    @Query(value = """
            INSERT INTO facebook_inbound_dedup (
                id, tenant_id, page_id, mid, status, attempts,
                processing_token, lease_expires_at, created_at, updated_at
            ) VALUES (
                :id, :tenantId, :pageId, :mid, 'PROCESSING', 1,
                :processingToken, :leaseExpiresAt, :now, :now
            )
            ON CONFLICT (tenant_id, page_id, mid) DO UPDATE
            SET status = 'PROCESSING',
                attempts = facebook_inbound_dedup.attempts + 1,
                processing_token = :processingToken,
                lease_expires_at = :leaseExpiresAt,
                failed_at = NULL,
                error_message = NULL,
                updated_at = :now
            WHERE facebook_inbound_dedup.status = 'FAILED'
               OR (facebook_inbound_dedup.status = 'PROCESSING'
                   AND (facebook_inbound_dedup.lease_expires_at IS NULL
                        OR facebook_inbound_dedup.lease_expires_at <= :now))
            """, nativeQuery = true)
    int claimForProcessing(
            @Param("id") UUID id,
            @Param("tenantId") Long tenantId,
            @Param("pageId") String pageId,
            @Param("mid") String mid,
            @Param("processingToken") UUID processingToken,
            @Param("leaseExpiresAt") LocalDateTime leaseExpiresAt,
            @Param("now") LocalDateTime now);

    @Modifying
    @Transactional(transactionManager = "spokesTransactionManager")
    @Query(value = """
            UPDATE facebook_inbound_dedup
            SET status = 'PROCESSED',
                processed_at = :now,
                failed_at = NULL,
                error_message = NULL,
                processing_token = NULL,
                lease_expires_at = NULL,
                updated_at = :now
            WHERE tenant_id = :tenantId AND page_id = :pageId AND mid = :mid
              AND status = 'PROCESSING' AND processing_token = :processingToken
            """, nativeQuery = true)
    int markProcessed(
            @Param("tenantId") Long tenantId,
            @Param("pageId") String pageId,
            @Param("mid") String mid,
            @Param("processingToken") UUID processingToken,
            @Param("now") LocalDateTime now);

    @Modifying
    @Transactional(transactionManager = "spokesTransactionManager")
    @Query(value = """
            UPDATE facebook_inbound_dedup
            SET status = 'FAILED',
                failed_at = :now,
                error_message = :errorMessage,
                processing_token = NULL,
                lease_expires_at = NULL,
                updated_at = :now
            WHERE tenant_id = :tenantId AND page_id = :pageId AND mid = :mid
              AND status = 'PROCESSING' AND processing_token = :processingToken
            """, nativeQuery = true)
    int markFailed(
            @Param("tenantId") Long tenantId,
            @Param("pageId") String pageId,
            @Param("mid") String mid,
            @Param("processingToken") UUID processingToken,
            @Param("errorMessage") String errorMessage,
            @Param("now") LocalDateTime now);

    @Modifying
    @Transactional(transactionManager = "spokesTransactionManager")
    @Query(value = """
            UPDATE facebook_inbound_dedup
            SET status = 'FAILED',
                failed_at = :now,
                error_message = 'Replay requested',
                processing_token = NULL,
                lease_expires_at = NULL,
                updated_at = :now
            WHERE tenant_id = :tenantId
              AND page_id = :pageId
              AND mid = :mid
              AND status != 'PROCESSING'
            """, nativeQuery = true)
    int resetForReplay(
            @Param("tenantId") Long tenantId,
            @Param("pageId") String pageId,
            @Param("mid") String mid,
            @Param("now") LocalDateTime now);

    @Modifying
    @Transactional(transactionManager = "spokesTransactionManager")
    @Query(value = """
            DELETE FROM facebook_inbound_dedup
            WHERE created_at < :cutoff
              AND status IN ('PROCESSED', 'FAILED')
            """, nativeQuery = true)
    int purgeTerminalBefore(@Param("cutoff") LocalDateTime cutoff);
}
