package com.chatbot.core.penny.repository;

import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.penny.model.PennyBotType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for PennyBot entities
 */
@Repository
public interface PennyBotRepository extends JpaRepository<PennyBot, UUID> {

    /**
     * Count active bots by tenant ID
     */
    @Query("SELECT COUNT(b) FROM PennyBot b WHERE b.tenantId = :tenantId AND b.isActive = true")
    Long countByTenantIdAndIsActiveTrue(@Param("tenantId") Long tenantId);

    /**
     * Find active bots by tenant ID
     */
    List<PennyBot> findByTenantIdAndIsActiveTrue(Long tenantId);

    /**
     * Find active bots by owner ID
     */
    List<PennyBot> findByOwnerIdAndIsActiveTrue(String ownerId);

    /**
     * Find all active bots by tenant ID and owner ID (multi-tenant safe)
     */
    List<PennyBot> findAllByTenantIdAndOwnerIdAndIsActiveTrue(Long tenantId, String ownerId);

    /**
     * Find bot by tenant ID and bot type
     */
    Optional<PennyBot> findByTenantIdAndBotTypeAndIsActiveTrue(Long tenantId, PennyBotType botType);

    /**
     * Check if tenant already has a bot of specific type
     */
    boolean existsByTenantIdAndBotTypeAndIsActiveTrue(Long tenantId, PennyBotType botType);

    /**
     * Find all active bots for a specific owner
     */
    @Query("SELECT b FROM PennyBot b WHERE b.ownerId = :ownerId AND b.isActive = true ORDER BY b.createdAt DESC")
    List<PennyBot> findActiveBotsByOwner(@Param("ownerId") String ownerId);

    /**
     * Find bot by tenant ID and owner ID
     */
    Optional<PennyBot> findByTenantIdAndOwnerIdAndIsActiveTrue(Long tenantId, String ownerId);

    /**
     * Count active bots by tenant
     */
    @Query("SELECT COUNT(b) FROM PennyBot b WHERE b.tenantId = :tenantId AND b.isActive = true")
    long countActiveBotsByTenant(@Param("tenantId") Long tenantId);

    /**
     * Find bots by penny bot ID
     */
    List<PennyBot> findByPennyBotIdAndIsActiveTrue(String pennyBotId);

    /**
     * Hard delete bot (xóa vĩnh viễn)
     */
    @Modifying
    @Transactional("messageTransactionManager")
    @Query("DELETE FROM PennyBot b WHERE b.id = :botId")
    void hardDeleteBot(@Param("botId") UUID botId);

    /**
     * Find bot by ID and tenant ID (for multi-tenant safety)
     */
    Optional<PennyBot> findByIdAndTenantId(UUID id, Long tenantId);

    /**
     * Find active bots by tenant ID with pagination (multi-tenant safe)
     */
    @Query("SELECT b FROM PennyBot b WHERE b.tenantId = :tenantId AND b.isActive = true ORDER BY b.createdAt DESC")
    org.springframework.data.domain.Page<PennyBot> findByTenantIdAndIsActiveTruePaged(
            @Param("tenantId") Long tenantId,
            org.springframework.data.domain.Pageable pageable);

    /**
     * Search active bots by tenant ID and bot name keyword (multi-tenant safe)
     */
    @Query("SELECT b FROM PennyBot b WHERE b.tenantId = :tenantId AND b.isActive = true " +
           "AND LOWER(b.botName) LIKE LOWER(CONCAT('%', :keyword, '%')) ORDER BY b.createdAt DESC")
    org.springframework.data.domain.Page<PennyBot> searchByTenantIdAndBotName(
            @Param("tenantId") Long tenantId,
            @Param("keyword") String keyword,
            org.springframework.data.domain.Pageable pageable);
}
