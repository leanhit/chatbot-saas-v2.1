package com.chatbot.core.message.store.repository;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    // Phương thức đã có: Tìm kiếm chính xác 1 Conversation dựa trên kết nối, người dùng ngoài và tenant
    @Query("SELECT c FROM Conversation c WHERE c.connectionId = :connectionId AND c.externalUserId = :externalUserId AND c.tenantId = :tenantId")
    Optional<Conversation> findByConnectionIdAndExternalUserIdAndTenantId(
        @Param("connectionId") UUID connectionId, 
        @Param("externalUserId") String externalUserId,
        @Param("tenantId") Long tenantId
    );

    // Phương thức đã có: Phân trang tất cả Conversations theo connectionId và tenant
    @Query("SELECT c FROM Conversation c WHERE c.connectionId = :connectionId AND c.tenantId = :tenantId")
    Page<Conversation> findByConnectionIdAndTenantId(
        @Param("connectionId") UUID connectionId, 
        @Param("tenantId") Long tenantId, 
        Pageable pageable
    );

    // 1. Phân trang và sắp xếp cho UI chính theo tenant - OPTIMIZED WITH BATCH SIZE
    @Query("SELECT c FROM Conversation c WHERE c.tenantId = :tenantId ORDER BY c.updatedAt DESC")
    Page<Conversation> findAllByTenantIdOrderByUpdatedAtDesc(
        @Param("tenantId") Long tenantId, 
        Pageable pageable
    );
    
    // 2. Lọc theo trạng thái, Agent phụ trách và tenant
    @Query("SELECT c FROM Conversation c WHERE c.status = :status AND c.agentAssignedId = :agentAssignedId AND c.tenantId = :tenantId")
    Page<Conversation> findByStatusAndAgentAssignedIdAndTenantId(
        @Param("status") ConversationStatus status, 
        @Param("agentAssignedId") Long agentAssignedId,
        @Param("tenantId") Long tenantId, 
        Pageable pageable
    );

    // 3. Lấy ra danh sách các ID tin nhắn cuối cùng cho một nhóm Conversation theo tenant
    @Query("SELECT c.lastMessageId FROM Conversation c WHERE c.id IN :conversationIds AND c.tenantId = :tenantId AND c.lastMessageId IS NOT NULL")
    List<Long> findLastMessageIdsByIdInAndTenantId(
        @Param("conversationIds") List<Long> conversationIds,
        @Param("tenantId") Long tenantId
    );

    // 4. Lọc linh hoạt theo connectionId, tenant và sắp xếp theo updatedAt
    @Query("SELECT c FROM Conversation c WHERE c.tenantId = :tenantId AND (:connectionId IS NULL OR c.connectionId = :connectionId) ORDER BY c.updatedAt DESC")
    Page<Conversation> findByConnectionIdFlexibleAndTenantId(
        @Param("connectionId") UUID connectionId,
        @Param("tenantId") Long tenantId, 
        Pageable pageable
    );

    // 5. Lọc theo Owner ID, tenant và sắp xếp theo updatedAt
    @Query("SELECT c FROM Conversation c WHERE c.ownerId = :ownerId AND c.tenantId = :tenantId ORDER BY c.updatedAt DESC")
    Page<Conversation> findByOwnerIdAndTenantIdOrderByUpdatedAtDesc(
        @Param("ownerId") String ownerId,
        @Param("tenantId") Long tenantId, 
        Pageable pageable
    );

    // 6. Tìm tất cả Conversation đang được Agent tiếp quản theo tenant
    @Query("SELECT c FROM Conversation c WHERE c.isTakenOverByAgent = :isTakenOverByAgent AND c.tenantId = :tenantId")
    List<Conversation> findByIsTakenOverByAgentAndTenantId(
        @Param("isTakenOverByAgent") Boolean isTakenOverByAgent,
        @Param("tenantId") Long tenantId
    );

    // 6a. Bot Inbox: Conversations đang được bot xử lý (isTakenOverByAgent = false) - Phân trang - OPTIMIZED
    @Query("SELECT c FROM Conversation c WHERE c.isTakenOverByAgent = false AND c.tenantId = :tenantId ORDER BY c.updatedAt DESC")
    Page<Conversation> findBotInboxConversationsByTenantId(
        @Param("tenantId") Long tenantId,
        Pageable pageable
    );

    // 6b. Agent Inbox: Conversations đang được agent xử lý (isTakenOverByAgent = true) - Phân trang - OPTIMIZED
    @Query("SELECT c FROM Conversation c WHERE c.isTakenOverByAgent = true AND c.tenantId = :tenantId ORDER BY c.updatedAt DESC")
    Page<Conversation> findAgentInboxConversationsByTenantId(
        @Param("tenantId") Long tenantId,
        Pageable pageable
    );
    
    // 6b. Tìm tất cả Conversation đang được Agent tiếp quản từ TẤT CẢ các tenant (cho Scheduler)
    @Query("SELECT c FROM Conversation c WHERE c.isTakenOverByAgent = :isTakenOverByAgent")
    List<Conversation> findAllByIsTakenOverByAgent(@Param("isTakenOverByAgent") Boolean isTakenOverByAgent);
    
    // 7. Tìm tất cả Conversation của Owner, Connection và tenant
    @Query("SELECT c FROM Conversation c WHERE c.ownerId = :ownerId AND c.connectionId = :connectionId AND c.tenantId = :tenantId ORDER BY c.updatedAt DESC")
    Page<Conversation> findByOwnerIdAndConnectionIdAndTenantIdOrderByUpdatedAtDesc(
        @Param("ownerId") String ownerId,
        @Param("connectionId") UUID connectionId,
        @Param("tenantId") Long tenantId,
        Pageable pageable
    );

    // 8. Tìm conversation theo ID và tenant
    @Query("SELECT c FROM Conversation c WHERE c.id = :id AND c.tenantId = :tenantId")
    Optional<Conversation> findByIdAndTenantId(
        @Param("id") Long id,
        @Param("tenantId") Long tenantId
    );
    
    // 9. Tìm conversation theo externalUserId và connectionId (cho agent messages)
    Optional<Conversation> findByExternalUserIdAndConnectionId(
        @Param("externalUserId") String externalUserId,
        @Param("connectionId") UUID connectionId
    );

    // 9b. Tìm tất cả conversations theo externalUserId sắp xếp theo updatedAt DESC
    @Query("SELECT c FROM Conversation c WHERE c.externalUserId = :externalUserId ORDER BY c.updatedAt DESC")
    List<Conversation> findByExternalUserId(@Param("externalUserId") String externalUserId);

    // 9c. Tìm tất cả conversations theo externalUserId trong tenant (cho customer journey)
    @Query("SELECT c FROM Conversation c WHERE c.externalUserId = :externalUserId AND c.tenantId = :tenantId ORDER BY c.createdAt ASC")
    List<Conversation> findByExternalUserIdAndTenantIdOrderByCreatedAtAsc(
        @Param("externalUserId") String externalUserId,
        @Param("tenantId") Long tenantId
    );
    
    // 10. Count methods for dashboard statistics
    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId")
    Long countByTenantId(@Param("tenantId") Long tenantId);
    
    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND c.createdAt >= :startDate")
    Long countByTenantIdAndCreatedAtAfter(@Param("tenantId") Long tenantId, @Param("startDate") java.time.LocalDateTime startDate);
    
    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND c.isTakenOverByAgent = :isTakenOverByAgent")
    Long countByTenantIdAndIsTakenOverByAgent(@Param("tenantId") Long tenantId, @Param("isTakenOverByAgent") Boolean isTakenOverByAgent);
    
    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND c.createdAt BETWEEN :startDate AND :endDate")
    Long countByTenantIdAndCreatedAtBetween(@Param("tenantId") Long tenantId, @Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);
    
    // Batch query for chart data - FIX N+1 PROBLEM
    @Query(value = "SELECT " +
           "DATE_TRUNC('day', created_at) as date, " +
           "COUNT(*) as count " +
           "FROM conversations " +
           "WHERE tenant_id = :tenantId " +
           "AND created_at BETWEEN :startDate AND :endDate " +
           "GROUP BY DATE_TRUNC('day', created_at) " +
           "ORDER BY date", nativeQuery = true)
    List<Object[]> getDailyChartStats(@Param("tenantId") Long tenantId, @Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);
    
    @Query(value = "SELECT " +
           "DATE_TRUNC('week', created_at) as date, " +
           "COUNT(*) as count " +
           "FROM conversations " +
           "WHERE tenant_id = :tenantId " +
           "AND created_at BETWEEN :startDate AND :endDate " +
           "GROUP BY DATE_TRUNC('week', created_at) " +
           "ORDER BY date", nativeQuery = true)
    List<Object[]> getWeeklyChartStats(@Param("tenantId") Long tenantId, @Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);
    
    @Query(value = "SELECT " +
           "DATE_TRUNC('month', created_at) as date, " +
           "COUNT(*) as count " +
           "FROM conversations " +
           "WHERE tenant_id = :tenantId " +
           "AND created_at BETWEEN :startDate AND :endDate " +
           "GROUP BY DATE_TRUNC('month', created_at) " +
           "ORDER BY date", nativeQuery = true)
    List<Object[]> getMonthlyChartStats(@Param("tenantId") Long tenantId, @Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);
    // Count distinct active users
    @Query("SELECT COUNT(DISTINCT c.externalUserId) FROM Conversation c WHERE c.tenantId = :tenantId AND c.updatedAt >= :since")
    Long countDistinctActiveUsers(@Param("tenantId") Long tenantId, @Param("since") java.time.LocalDateTime since);

    // Search conversations by query
    @Query("SELECT c FROM Conversation c WHERE c.ownerId = :ownerId AND c.tenantId = :tenantId AND " +
           "(LOWER(c.userName) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.externalUserId) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY c.updatedAt DESC")
    Page<Conversation> searchByOwnerIdAndTenantId(
        @Param("ownerId") String ownerId,
        @Param("tenantId") Long tenantId,
        @Param("query") String query,
        Pageable pageable
    );

    // Unified inbox: filter theo channel
    @Query("SELECT c FROM Conversation c WHERE c.ownerId = :ownerId AND c.tenantId = :tenantId AND c.channel = :channel ORDER BY c.updatedAt DESC")
    Page<Conversation> findByOwnerIdAndTenantIdAndChannelOrderByUpdatedAtDesc(
        @Param("ownerId") String ownerId,
        @Param("tenantId") Long tenantId,
        @Param("channel") Channel channel,
        Pageable pageable
    );

    // Unified inbox: search kết hợp query + channel
    @Query("SELECT c FROM Conversation c WHERE c.ownerId = :ownerId AND c.tenantId = :tenantId AND c.channel = :channel AND " +
           "(LOWER(c.userName) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.externalUserId) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY c.updatedAt DESC")
    Page<Conversation> searchByOwnerIdAndTenantIdAndChannel(
        @Param("ownerId") String ownerId,
        @Param("tenantId") Long tenantId,
        @Param("query") String query,
        @Param("channel") Channel channel,
        Pageable pageable
    );

    @Query("""
        SELECT c FROM Conversation c
        WHERE c.tenantId = :tenantId
          AND (:isTakenOverByAgent IS NULL OR c.isTakenOverByAgent = :isTakenOverByAgent)
          AND (:ownerId IS NULL OR c.ownerId = :ownerId)
          AND (:connectionId IS NULL OR c.connectionId = :connectionId)
          AND (:connectionIds IS NULL OR c.connectionId IN :connectionIds)
          AND (:status IS NULL OR c.status = :status)
          AND (:agentAssignedId IS NULL OR c.agentAssignedId = :agentAssignedId)
          AND (:unassigned IS NULL OR (:unassigned = true AND c.agentAssignedId IS NULL))
          AND (:unread IS NULL
               OR (:unread = true AND EXISTS (
                    SELECT m.id FROM Message m
                    WHERE m.conversationId = c.id
                      AND m.tenantId = :tenantId
                      AND m.sender = 'user'
                      AND m.isRead = false))
               OR (:unread = false AND NOT EXISTS (
                    SELECT m.id FROM Message m
                    WHERE m.conversationId = c.id
                      AND m.tenantId = :tenantId
                      AND m.sender = 'user'
                      AND m.isRead = false)))
          AND (:slaBreached IS NULL
               OR (:slaBreached = true AND COALESCE(c.slaBreachCount, 0) > 0)
               OR (:slaBreached = false AND COALESCE(c.slaBreachCount, 0) = 0))
        ORDER BY c.updatedAt DESC
        """)
    Page<Conversation> searchInbox(
        @Param("tenantId") Long tenantId,
        @Param("isTakenOverByAgent") Boolean isTakenOverByAgent,
        @Param("ownerId") String ownerId,
        @Param("connectionId") UUID connectionId,
        @Param("connectionIds") java.util.Collection<UUID> connectionIds,
        @Param("status") ConversationStatus status,
        @Param("agentAssignedId") Long agentAssignedId,
        @Param("unassigned") Boolean unassigned,
        @Param("unread") Boolean unread,
        @Param("slaBreached") Boolean slaBreached,
        Pageable pageable
    );

    // Web chat PII retention: WEB conversations chưa purge, inactive trước cutoff
    @Query("SELECT c FROM Conversation c WHERE c.channel = :channel AND c.updatedAt < :cutoff " +
           "AND (c.externalUserId IS NULL OR c.externalUserId NOT LIKE 'purged_%')")
    List<Conversation> findByChannelAndUpdatedAtBeforeAndNotPurged(
        @Param("channel") Channel channel,
        @Param("cutoff") java.time.LocalDateTime cutoff
    );

    // SLA Monitoring: Find all conversations by tenant
    List<Conversation> findByTenantId(@Param("tenantId") Long tenantId);

    // SLA Monitoring: Find conversations by tenant and status
    List<Conversation> findByTenantIdAndStatus(
        @Param("tenantId") Long tenantId,
        @Param("status") ConversationStatus status
    );

    // Tenant public API: paged conversations by tenant + status
    Page<Conversation> findByTenantIdAndStatus(
        Long tenantId,
        ConversationStatus status,
        Pageable pageable
    );

    // Timeout Workflow: Find conversations by status (tenant-independent for scheduled jobs)
    List<Conversation> findByStatus(@Param("status") ConversationStatus status);
    
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional(value = "messageTransactionManager", rollbackFor = Exception.class)
    @Query("DELETE FROM Conversation c WHERE c.tenantId = :tenantId")
    int deleteByTenantId(@Param("tenantId") Long tenantId);

    // Satisfaction and Resolution tracking queries
    @Query("SELECT AVG(c.userSatisfactionRating) FROM Conversation c WHERE c.tenantId = :tenantId AND c.userSatisfactionRating IS NOT NULL")
    Double getAverageSatisfactionRating(@Param("tenantId") Long tenantId);

    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND c.resolutionStatus = 'resolved'")
    Long countResolvedConversations(@Param("tenantId") Long tenantId);

    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND c.resolutionStatus = 'unresolved'")
    Long countUnresolvedConversations(@Param("tenantId") Long tenantId);

    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND c.resolutionStatus = 'pending'")
    Long countPendingConversations(@Param("tenantId") Long tenantId);

    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND (c.resolutionStatus IS NULL OR c.resolutionStatus = 'pending')")
    Long countTotalConversationsForResolution(@Param("tenantId") Long tenantId);

    @Query("SELECT COUNT(c) > 0 FROM Conversation c WHERE c.connectionId IN :connectionIds AND c.updatedAt >= :since")
    boolean existsByConnectionIdInAndUpdatedAtAfter(
        @Param("connectionIds") List<UUID> connectionIds,
        @Param("since") java.time.LocalDateTime since
    );

    // Agent Reassignment: Find conversations with assigned agents
    @Query("SELECT c FROM Conversation c WHERE c.tenantId = :tenantId AND c.agentAssignedId IS NOT NULL")
    List<Conversation> findByTenantIdAndAgentAssignedIdIsNotNull(@Param("tenantId") Long tenantId);

    // ========== Agent Conversation Statistics Queries ==========

    // Total conversations assigned to agent within period
    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND c.agentAssignedId = :agentId AND c.createdAt >= :since")
    Long countByAgentAndPeriod(@Param("tenantId") Long tenantId, @Param("agentId") Long agentId, @Param("since") java.time.LocalDateTime since);

    // Count by resolution status for agent within period
    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND c.agentAssignedId = :agentId AND c.resolutionStatus = :status AND c.createdAt >= :since")
    Long countByAgentAndStatusAndPeriod(@Param("tenantId") Long tenantId, @Param("agentId") Long agentId, @Param("status") String status, @Param("since") java.time.LocalDateTime since);

    // Avg CSAT for agent within period
    @Query("SELECT AVG(c.userSatisfactionRating) FROM Conversation c WHERE c.tenantId = :tenantId AND c.agentAssignedId = :agentId AND c.userSatisfactionRating IS NOT NULL AND c.createdAt >= :since")
    Double getAvgCsatByAgentAndPeriod(@Param("tenantId") Long tenantId, @Param("agentId") Long agentId, @Param("since") java.time.LocalDateTime since);

    // Avg first response time (seconds) for agent within period
    @Query(value = "SELECT AVG(EXTRACT(EPOCH FROM (first_agent_response_time - created_at))) FROM conversations WHERE tenant_id = :tenantId AND agent_assigned_id = :agentId AND first_agent_response_time IS NOT NULL AND created_at >= :since", nativeQuery = true)
    Double getAvgFirstResponseSecondsByAgent(@Param("tenantId") Long tenantId, @Param("agentId") Long agentId, @Param("since") java.time.LocalDateTime since);

    // Sum SLA breaches for agent within period
    @Query("SELECT COALESCE(SUM(c.slaBreachCount), 0) FROM Conversation c WHERE c.tenantId = :tenantId AND c.agentAssignedId = :agentId AND c.createdAt >= :since")
    Long sumSlaBreachesByAgent(@Param("tenantId") Long tenantId, @Param("agentId") Long agentId, @Param("since") java.time.LocalDateTime since);

    // Daily stats for bar chart (native SQL)
    @Query(value = "SELECT DATE(created_at) as date, COUNT(*) as total, SUM(CASE WHEN resolution_status='resolved' THEN 1 ELSE 0 END) as resolved FROM conversations WHERE tenant_id = :tenantId AND agent_assigned_id = :agentId AND created_at >= :since GROUP BY DATE(created_at) ORDER BY date", nativeQuery = true)
    List<Object[]> getDailyStatsByAgent(@Param("tenantId") Long tenantId, @Param("agentId") Long agentId, @Param("since") java.time.LocalDateTime since);

    // Phase 5 analytics: conversations created in date range
    @Query("SELECT c FROM Conversation c WHERE c.tenantId = :tenantId AND c.createdAt BETWEEN :from AND :to")
    List<Conversation> findByTenantIdAndCreatedAtBetween(
        @Param("tenantId") Long tenantId,
        @Param("from") java.time.LocalDateTime from,
        @Param("to") java.time.LocalDateTime to);

    // Phase 5 analytics: conversations resolved in date range
    @Query("SELECT c FROM Conversation c WHERE c.tenantId = :tenantId AND c.resolutionTime BETWEEN :from AND :to")
    List<Conversation> findByTenantIdAndResolutionTimeBetween(
        @Param("tenantId") Long tenantId,
        @Param("from") java.time.LocalDateTime from,
        @Param("to") java.time.LocalDateTime to);

    // Phase 4: tenant-scoped lookup by externalUserId (customer timeline)
    @Query("SELECT c FROM Conversation c WHERE c.externalUserId = :externalUserId AND c.tenantId = :tenantId ORDER BY c.updatedAt DESC")
    List<Conversation> findByExternalUserIdAndTenantId(
        @Param("externalUserId") String externalUserId,
        @Param("tenantId") Long tenantId);

    // Phase 5 analytics: conversations escalated in date range
    @Query("SELECT c FROM Conversation c WHERE c.tenantId = :tenantId AND c.lastEscalatedAt BETWEEN :from AND :to")
    List<Conversation> findByTenantIdAndLastEscalatedAtBetween(
        @Param("tenantId") Long tenantId,
        @Param("from") java.time.LocalDateTime from,
        @Param("to") java.time.LocalDateTime to);

    // Phase 5 analytics: count escalated conversations in date range
    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND c.lastEscalatedAt BETWEEN :from AND :to")
    long countByTenantIdAndLastEscalatedAtBetween(
        @Param("tenantId") Long tenantId,
        @Param("from") java.time.LocalDateTime from,
        @Param("to") java.time.LocalDateTime to);

    // Data retention: hard-delete soft-deleted conversations older than cutoff
    @Modifying
    @Transactional(value = "messageTransactionManager", rollbackFor = Exception.class)
    @Query(value = "DELETE FROM conversations WHERE is_deleted = true AND updated_at < :cutoff", nativeQuery = true)
    int purgeSoftDeletedBefore(@Param("cutoff") java.time.LocalDateTime cutoff);

    // ========== CRM Report (Epic 2.5) ==========

    @Query(value = "SELECT COUNT(*) FROM conversations WHERE tenant_id = :tenantId AND created_at BETWEEN :from AND :to " +
           "AND (is_deleted IS NULL OR is_deleted = false)", nativeQuery = true)
    Long countInRange(@Param("tenantId") Long tenantId,
                      @Param("from") java.time.LocalDateTime from,
                      @Param("to") java.time.LocalDateTime to);

    @Query(value = "SELECT channel, COUNT(*) FROM conversations WHERE tenant_id = :tenantId AND created_at BETWEEN :from AND :to " +
           "AND (is_deleted IS NULL OR is_deleted = false) GROUP BY channel", nativeQuery = true)
    List<Object[]> countByChannelInRange(@Param("tenantId") Long tenantId,
                                         @Param("from") java.time.LocalDateTime from,
                                         @Param("to") java.time.LocalDateTime to);

    @Query(value = "SELECT status, COUNT(*) FROM conversations WHERE tenant_id = :tenantId AND created_at BETWEEN :from AND :to " +
           "AND (is_deleted IS NULL OR is_deleted = false) GROUP BY status", nativeQuery = true)
    List<Object[]> countByStatusInRange(@Param("tenantId") Long tenantId,
                                        @Param("from") java.time.LocalDateTime from,
                                        @Param("to") java.time.LocalDateTime to);

    @Query(value = "SELECT resolution_status, COUNT(*) FROM conversations WHERE tenant_id = :tenantId AND created_at BETWEEN :from AND :to " +
           "AND (is_deleted IS NULL OR is_deleted = false) GROUP BY resolution_status", nativeQuery = true)
    List<Object[]> countByResolutionStatusInRange(@Param("tenantId") Long tenantId,
                                                  @Param("from") java.time.LocalDateTime from,
                                                  @Param("to") java.time.LocalDateTime to);

    @Query(value = "SELECT AVG(EXTRACT(EPOCH FROM (first_agent_response_time - created_at))) FROM conversations " +
           "WHERE tenant_id = :tenantId AND first_agent_response_time IS NOT NULL AND created_at BETWEEN :from AND :to " +
           "AND (is_deleted IS NULL OR is_deleted = false)", nativeQuery = true)
    Double avgFirstAgentResponseSecondsInRange(@Param("tenantId") Long tenantId,
                                               @Param("from") java.time.LocalDateTime from,
                                               @Param("to") java.time.LocalDateTime to);

    @Query(value = "SELECT AVG(EXTRACT(EPOCH FROM (first_bot_response_time - created_at))) FROM conversations " +
           "WHERE tenant_id = :tenantId AND first_bot_response_time IS NOT NULL AND created_at BETWEEN :from AND :to " +
           "AND (is_deleted IS NULL OR is_deleted = false)", nativeQuery = true)
    Double avgFirstBotResponseSecondsInRange(@Param("tenantId") Long tenantId,
                                             @Param("from") java.time.LocalDateTime from,
                                             @Param("to") java.time.LocalDateTime to);

    @Query(value = "SELECT AVG(EXTRACT(EPOCH FROM (resolution_time - created_at))) FROM conversations " +
           "WHERE tenant_id = :tenantId AND resolution_time IS NOT NULL AND resolution_time >= created_at " +
           "AND created_at BETWEEN :from AND :to AND (is_deleted IS NULL OR is_deleted = false)", nativeQuery = true)
    Double avgResolutionSecondsInRange(@Param("tenantId") Long tenantId,
                                       @Param("from") java.time.LocalDateTime from,
                                       @Param("to") java.time.LocalDateTime to);

    @Query(value = "SELECT COUNT(*) FROM conversations WHERE tenant_id = :tenantId AND resolution_time IS NOT NULL " +
           "AND created_at BETWEEN :from AND :to AND (is_deleted IS NULL OR is_deleted = false)", nativeQuery = true)
    Long countResolvedInRange(@Param("tenantId") Long tenantId,
                              @Param("from") java.time.LocalDateTime from,
                              @Param("to") java.time.LocalDateTime to);

    // Agent workload: per-agent aggregates trong range
    @Query(value = "SELECT agent_assigned_id, COUNT(*) AS total, " +
           "SUM(CASE WHEN resolution_status = 'resolved' THEN 1 ELSE 0 END) AS resolved, " +
           "AVG(EXTRACT(EPOCH FROM (first_agent_response_time - created_at))) AS avg_first_resp_sec, " +
           "SUM(CASE WHEN status = 'open' THEN 1 ELSE 0 END) AS open_count " +
           "FROM conversations WHERE tenant_id = :tenantId AND agent_assigned_id IS NOT NULL " +
           "AND created_at BETWEEN :from AND :to AND (is_deleted IS NULL OR is_deleted = false) " +
           "GROUP BY agent_assigned_id", nativeQuery = true)
    List<Object[]> agentWorkloadInRange(@Param("tenantId") Long tenantId,
                                        @Param("from") java.time.LocalDateTime from,
                                        @Param("to") java.time.LocalDateTime to);

    // CRM report CSV export: list conversations trong range
    @Query("SELECT c FROM Conversation c WHERE c.tenantId = :tenantId AND c.createdAt BETWEEN :from AND :to " +
           "AND c.isDeleted = false ORDER BY c.createdAt")
    List<Conversation> findForCrmReport(@Param("tenantId") Long tenantId,
                                        @Param("from") java.time.LocalDateTime from,
                                        @Param("to") java.time.LocalDateTime to);
}