package com.chatbot.core.message.usage.repository;

import com.chatbot.core.message.usage.model.UsageDailyAggregate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface UsageDailyAggregateRepository
        extends JpaRepository<UsageDailyAggregate, UsageDailyAggregate.Key> {

    List<UsageDailyAggregate> findByTenantIdAndPeriodStartBetweenOrderByPeriodStartDesc(
            Long tenantId, LocalDate from, LocalDate to);

    @Query("SELECT COALESCE(SUM(a.units), 0) FROM UsageDailyAggregate a " +
           "WHERE a.tenantId = :tenantId AND a.eventType = :eventType " +
           "AND a.periodStart >= :from AND a.periodStart <= :to")
    long sumUnits(@Param("tenantId") Long tenantId,
                  @Param("eventType") String eventType,
                  @Param("from") LocalDate from,
                  @Param("to") LocalDate to);
}
