package com.chatbot.core.message.usage.repository;

import com.chatbot.core.message.usage.model.UsageEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface UsageEventRepository extends JpaRepository<UsageEvent, UUID> {
    boolean existsByIdempotencyKey(String idempotencyKey);

    boolean existsByTenantIdAndIdempotencyKey(Long tenantId, String idempotencyKey);

    @Query("SELECT COALESCE(SUM(e.units), 0) FROM UsageEvent e " +
           "WHERE e.tenantId = :tenantId AND e.eventType = :eventType " +
           "AND e.occurredAt >= :from AND e.occurredAt < :to")
    long sumUnits(@Param("tenantId") Long tenantId,
                  @Param("eventType") String eventType,
                  @Param("from") LocalDateTime from,
                  @Param("to") LocalDateTime to);

    @Query("SELECT COUNT(e) FROM UsageEvent e " +
           "WHERE e.tenantId = :tenantId AND e.eventType = :eventType " +
           "AND e.occurredAt >= :from AND e.occurredAt < :to")
    long countUnits(@Param("tenantId") Long tenantId,
                    @Param("eventType") String eventType,
                    @Param("from") LocalDateTime from,
                    @Param("to") LocalDateTime to);

    @Query("SELECT DISTINCT e.eventType FROM UsageEvent e " +
           "WHERE e.tenantId = :tenantId AND e.occurredAt >= :from AND e.occurredAt < :to")
    List<String> findEventTypes(@Param("tenantId") Long tenantId,
                                @Param("from") LocalDateTime from,
                                @Param("to") LocalDateTime to);

    @Query("SELECT DISTINCT e.tenantId FROM UsageEvent e " +
           "WHERE e.occurredAt >= :from AND e.occurredAt < :to")
    List<Long> findTenantIds(@Param("from") LocalDateTime from,
                             @Param("to") LocalDateTime to);
}
