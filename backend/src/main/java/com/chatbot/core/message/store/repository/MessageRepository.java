package com.chatbot.core.message.store.repository;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, Long> {

    // Phương thức đã có: Lấy tin nhắn theo ConversationId và tenantId, sắp xếp ngược thời gian
    @Query("SELECT m FROM Message m WHERE m.conversationId = :conversationId AND m.tenantId = :tenantId ORDER BY m.createdAt DESC")
    Page<Message> findByConversationIdAndTenantIdOrderByCreatedAtDesc(
        @Param("conversationId") Long conversationId, 
        @Param("tenantId") Long tenantId, 
        Pageable pageable
    );

    // GDPR export: all messages of a conversation in chronological order
    @Query("SELECT m FROM Message m WHERE m.conversationId = :conversationId AND m.tenantId = :tenantId ORDER BY m.createdAt ASC")
    List<Message> findByConversationIdAndTenantIdOrderByCreatedAtAsc(
        @Param("conversationId") Long conversationId,
        @Param("tenantId") Long tenantId);

    // Phương thức mới 1: Đếm số lượng tin nhắn chưa đọc trong 1 Conversation
    @Query("SELECT COUNT(m) FROM Message m WHERE m.conversationId = :conversationId AND m.tenantId = :tenantId AND m.isRead = :isRead")
    long countByConversationIdAndTenantIdAndIsRead(
        @Param("conversationId") Long conversationId, 
        @Param("tenantId") Long tenantId, 
        @Param("isRead") Boolean isRead
    );
    
    // Phương thức mới 2: Truy vấn nhiều tin nhắn bằng ID và tenantId
    @Query("SELECT m FROM Message m WHERE m.id IN :ids AND m.tenantId = :tenantId")
    List<Message> findAllByIdInAndTenantId(@Param("ids") List<Long> ids, @Param("tenantId") Long tenantId);

    @Query("""
        SELECT new com.chatbot.core.message.store.repository.ConversationUnreadCount(
            m.conversationId, COUNT(m.id))
        FROM Message m
        WHERE m.conversationId IN :conversationIds
          AND m.tenantId = :tenantId
          AND m.sender = 'user'
          AND m.isRead = false
        GROUP BY m.conversationId
        """)
    List<ConversationUnreadCount> findUnreadCountsByConversationIdsAndTenantId(
        @Param("conversationIds") List<Long> conversationIds,
        @Param("tenantId") Long tenantId
    );
    
    // Phương thức xóa tin nhắn theo conversationId và tenantId
    @Modifying
    @Transactional(value = "messageTransactionManager", rollbackFor = Exception.class)
    @Query("DELETE FROM Message m WHERE m.conversationId = :conversationId AND m.tenantId = :tenantId")
    int deleteByConversationIdAndTenantId(
        @Param("conversationId") Long conversationId, 
        @Param("tenantId") Long tenantId
    );
    
    // Tìm tin nhắn theo ID, tenantId và kiểm tra owner thông qua conversation - OPTIMIZED WITH JOIN
    @Query("SELECT m FROM Message m JOIN Conversation c ON m.conversationId = c.id WHERE m.id = :messageId AND m.tenantId = :tenantId AND c.ownerId = :ownerId")
    Optional<Message> findByIdAndTenantIdAndOwnerId(
        @Param("messageId") Long messageId, 
        @Param("tenantId") Long tenantId, 
        @Param("ownerId") String ownerId
    );
    
    // Tìm nhiều tin nhắn theo danh sách ID, tenantId và kiểm tra owner - OPTIMIZED WITH JOIN
    @Query("SELECT m FROM Message m JOIN Conversation c ON m.conversationId = c.id WHERE m.id IN :messageIds AND m.tenantId = :tenantId AND c.ownerId = :ownerId")
    List<Message> findAllByIdsAndTenantIdAndOwnerId(
        @Param("messageIds") List<Long> messageIds, 
        @Param("tenantId") Long tenantId, 
        @Param("ownerId") String ownerId
    );
    
    // Lấy tất cả tin nhắn của một conversation với tenantId
    @Query("SELECT m FROM Message m WHERE m.conversationId = :conversationId AND m.tenantId = :tenantId")
    List<Message> findByConversationIdAndTenantId(
        @Param("conversationId") Long conversationId, 
        @Param("tenantId") Long tenantId
    );

    @Query("""
        SELECT m FROM Message m
        WHERE m.conversationId IN :conversationIds AND m.tenantId = :tenantId
        ORDER BY m.conversationId ASC, m.createdAt ASC
        """)
    List<Message> findByConversationIdInAndTenantIdOrderByConversationIdAscCreatedAtAsc(
        @Param("conversationIds") List<Long> conversationIds,
        @Param("tenantId") Long tenantId);
    
    // Xóa tất cả tin nhắn thuộc các conversation được chỉ định và tenantId
    @Modifying
    @Query("DELETE FROM Message m WHERE m.conversationId IN :conversationIds AND m.tenantId = :tenantId")
    int deleteAllByConversationIdInAndTenantId(
        @Param("conversationIds") List<Long> conversationIds, 
        @Param("tenantId") Long tenantId
    );
    
    // Count methods for dashboard statistics - OPTIMIZED
    @Query(value = "SELECT COUNT(m.id) FROM messages m " +
           "INNER JOIN conversations c ON m.conversation_id = c.id " +
           "WHERE c.tenant_id = :tenantId", nativeQuery = true)
    Long countByConversationTenantId(@Param("tenantId") Long tenantId);
    
    @Query(value = "SELECT COUNT(m.id) FROM messages m " +
           "INNER JOIN conversations c ON m.conversation_id = c.id " +
           "WHERE c.tenant_id = :tenantId AND m.created_at >= :startDate", nativeQuery = true)
    Long countByConversationTenantIdAndCreatedAtAfter(@Param("tenantId") Long tenantId, @Param("startDate") java.time.LocalDateTime startDate);
    
    // Find message by ID and tenantId
    Optional<Message> findByIdAndTenantId(Long messageId, Long tenantId);

    @Modifying
    @Transactional(value = "messageTransactionManager", rollbackFor = Exception.class)
    @Query("DELETE FROM Message m WHERE m.id = :messageId AND m.tenantId = :tenantId")
    int deleteByIdAndTenantId(@Param("messageId") Long messageId, @Param("tenantId") Long tenantId);
    
    // Find message by external message ID and tenantId (for idempotency)
    Optional<Message> findByExternalMessageIdAndTenantId(String externalMessageId, Long tenantId);

    @Query("""
        SELECT MAX(COALESCE(m.sentTime, m.createdAt))
        FROM Message m
        JOIN Conversation c ON c.id = m.conversationId
        WHERE m.sender = 'user'
          AND m.tenantId = :tenantId
          AND c.tenantId = :tenantId
          AND c.connectionId = :connectionId
          AND c.externalUserId = :externalUserId
          AND c.channel = :channel
        """)
    LocalDateTime findLastUserMessageAt(
        @Param("tenantId") Long tenantId,
        @Param("connectionId") UUID connectionId,
        @Param("externalUserId") String externalUserId,
        @Param("channel") Channel channel);

    // Count messages by sender and tenantId
    @Query("SELECT COUNT(m) FROM Message m WHERE m.sender = :sender AND m.tenantId = :tenantId")
    Long countBySenderAndTenantId(@Param("sender") String sender, @Param("tenantId") Long tenantId);
    
    @Modifying
    @Transactional(value = "messageTransactionManager", rollbackFor = Exception.class)
    @Query("DELETE FROM Message m WHERE m.tenantId = :tenantId")
    int deleteByTenantId(@Param("tenantId") Long tenantId);

    // Phase 5 analytics: messages in date range
    @Query("SELECT m FROM Message m WHERE m.tenantId = :tenantId AND m.createdAt BETWEEN :from AND :to")
    List<Message> findByTenantIdAndCreatedAtBetween(
        @Param("tenantId") Long tenantId,
        @Param("from") java.time.LocalDateTime from,
        @Param("to") java.time.LocalDateTime to);

    // Phase 5 analytics: count messages in date range (avoid loading entities)
    @Query("SELECT COUNT(m) FROM Message m WHERE m.tenantId = :tenantId AND m.createdAt BETWEEN :from AND :to")
    long countByTenantIdAndCreatedAtBetween(
        @Param("tenantId") Long tenantId,
        @Param("from") java.time.LocalDateTime from,
        @Param("to") java.time.LocalDateTime to);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.tenantId = :tenantId AND m.createdAt BETWEEN :from AND :to AND LOWER(m.sender) = :sender")
    long countByTenantIdAndCreatedAtBetweenAndSender(
        @Param("tenantId") Long tenantId,
        @Param("from") java.time.LocalDateTime from,
        @Param("to") java.time.LocalDateTime to,
        @Param("sender") String sender);

    // Data retention: hard-delete soft-deleted messages older than cutoff
    @Modifying
    @Transactional(value = "messageTransactionManager", rollbackFor = Exception.class)
    @Query(value = "DELETE FROM messages WHERE is_deleted = true AND updated_at < :cutoff", nativeQuery = true)
    int purgeSoftDeletedBefore(@Param("cutoff") java.time.LocalDateTime cutoff);
}