// src/main/java/com/chatbot/connections/repositories/FacebookConnectionRepository.java

package com.chatbot.spokes.facebook.connection.repository;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import org.springframework.data.domain.Page; // Thêm dòng này
import org.springframework.data.domain.Pageable; // Thêm dòng này
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List; 
import java.util.Optional;
import java.util.UUID;

public interface FacebookConnectionRepository extends JpaRepository<FacebookConnection, UUID> {
    // Tìm theo BotId và tenantId
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.botId = :botId AND fc.tenantId = :tenantId AND fc.deletedAt IS NULL")
    Optional<FacebookConnection> findByBotIdAndTenantId(@Param("botId") String botId, @Param("tenantId") Long tenantId);
    
    // 4. Tìm theo pageId (cho webhook lookup - không cần tenantId) - trả về List vì có thể nhiều connections
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.pageId = :pageId AND fc.isEnabled = true AND fc.isActive = true AND fc.deletedAt IS NULL")
    List<FacebookConnection> findByPageIdForWebhook(@Param("pageId") String pageId);
    
    // 4b. Tìm tất cả theo pageId (để debug)
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.pageId = :pageId")
    List<FacebookConnection> findAllByPageId(@Param("pageId") String pageId);
    
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.tenantId = :tenantId AND fc.pageId = :pageId")
    Optional<FacebookConnection> findByTenantIdAndPageId(@Param("tenantId") Long tenantId, @Param("pageId") String pageId);
    
    // Tìm theo ownerId và tenantId
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.ownerId = :ownerId AND fc.tenantId = :tenantId AND fc.deletedAt IS NULL")
    List<FacebookConnection> findByOwnerIdAndTenantId(@Param("ownerId") String ownerId, @Param("tenantId") Long tenantId);
    
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.ownerId = :ownerId AND fc.tenantId = :tenantId AND fc.deletedAt IS NULL")
    Page<FacebookConnection> findByOwnerIdAndTenantId(@Param("ownerId") String ownerId, @Param("tenantId") Long tenantId, Pageable pageable);

    // Tìm theo ownerId, isActive và tenantId
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.ownerId = :ownerId AND fc.isActive = true AND fc.tenantId = :tenantId AND fc.deletedAt IS NULL")
    List<FacebookConnection> findByOwnerIdAndIsActiveTrueAndTenantId(@Param("ownerId") String ownerId, @Param("tenantId") Long tenantId);
    
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.ownerId = :ownerId AND fc.isActive = true AND fc.tenantId = :tenantId AND fc.deletedAt IS NULL")
    Page<FacebookConnection> findByOwnerIdAndIsActiveTrueAndTenantId(@Param("ownerId") String ownerId, @Param("tenantId") Long tenantId, Pageable pageable);

    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.tenantId = :tenantId AND fc.pageId = :pageId AND fc.isActive = true AND fc.deletedAt IS NULL")
    Optional<FacebookConnection> findByTenantIdAndPageIdAndIsActiveTrue(@Param("tenantId") Long tenantId, @Param("pageId") String pageId);
    
    // Tìm theo botId, ownerId và tenantId
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.botId = :botId AND fc.ownerId = :ownerId AND fc.tenantId = :tenantId AND fc.deletedAt IS NULL")
    Page<FacebookConnection> findByBotIdAndOwnerIdAndTenantId(@Param("botId") String botId, @Param("ownerId") String ownerId, @Param("tenantId") Long tenantId, Pageable pageable);
    
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.botId = :botId AND fc.ownerId = :ownerId AND fc.tenantId = :tenantId AND fc.deletedAt IS NULL")
    List<FacebookConnection> findByBotIdAndOwnerIdAndTenantId(@Param("botId") String botId, @Param("ownerId") String ownerId, @Param("tenantId") Long tenantId);
    
    // Simple query like traloitudongV2 - no tenant context needed
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.pageId = :pageId AND fc.isActive = true AND fc.deletedAt IS NULL")
    Optional<FacebookConnection> findByPageIdAndIsActiveTrue(@Param("pageId") String pageId);

    // Token expiry related queries
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.isActive = true AND fc.deletedAt IS NULL")
    List<FacebookConnection> findByIsActiveTrue();

    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.tokenExpiresAt <= :expiry AND fc.isActive = true AND fc.deletedAt IS NULL")
    List<FacebookConnection> findTokensExpiringBefore(@Param("expiry") LocalDateTime expiry);
    
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.tenantId = :tenantId AND fc.isActive = true AND fc.deletedAt IS NULL")
    List<FacebookConnection> findByTenantIdAndIsActiveTrue(@Param("tenantId") Long tenantId);

    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.tenantId = :tenantId AND fc.isActive = true AND fc.deletedAt IS NULL")
    Page<FacebookConnection> findByTenantIdAndIsActiveTrue(
            @Param("tenantId") Long tenantId, Pageable pageable);
    
    // Tìm theo botId và isActive (cho agent messages)
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.botId = :botId AND fc.isActive = true AND fc.deletedAt IS NULL")
    Optional<FacebookConnection> findByBotIdAndIsActiveTrue(@Param("botId") String botId);
    
    // Tìm tất cả theo botId và isActive (return List cho nhiều pages per bot)
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.botId = :botId AND fc.isActive = true AND fc.deletedAt IS NULL")
    List<FacebookConnection> findAllByBotIdAndIsActiveTrue(@Param("botId") String botId);
    
    // Tìm theo botId, tenantId và isActive (phiên bản cũ style)
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.botId = :botId AND fc.tenantId = :tenantId AND fc.isActive = true AND fc.deletedAt IS NULL")
    Optional<FacebookConnection> findByBotIdAndTenantIdAndIsActiveTrue(@Param("botId") String botId, @Param("tenantId") Long tenantId);
    
    // Tìm theo botId, tenantId và isActive (return List cho nhiều pages per bot)
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.botId = :botId AND fc.tenantId = :tenantId AND fc.isActive = true AND fc.deletedAt IS NULL")
    List<FacebookConnection> findAllByBotIdAndTenantIdAndIsActiveTrue(@Param("botId") String botId, @Param("tenantId") Long tenantId);
    
    // Count method for dashboard statistics
    @Query("SELECT COUNT(fc) FROM FacebookConnection fc WHERE fc.tenantId = :tenantId AND fc.isActive = true AND fc.deletedAt IS NULL")
    Long countByTenantIdAndIsActiveTrue(@Param("tenantId") Long tenantId);

    // Any-state lookup (bao gồm soft-deleted) — dùng cho inbox status classification/filter
    @Query("SELECT fc FROM FacebookConnection fc WHERE fc.tenantId = :tenantId")
    List<FacebookConnection> findAllByTenantId(@Param("tenantId") Long tenantId);

}