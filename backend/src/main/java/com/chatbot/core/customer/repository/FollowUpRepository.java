package com.chatbot.core.customer.repository;

import com.chatbot.core.customer.model.FollowUp;
import com.chatbot.core.customer.model.FollowUpStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface FollowUpRepository extends JpaRepository<FollowUp, Long> {

    List<FollowUp> findByTenantIdOrderByDueAtAsc(Long tenantId);

    List<FollowUp> findByTenantIdAndStatusOrderByDueAtAsc(Long tenantId, FollowUpStatus status);

    List<FollowUp> findByTenantIdAndCustomerProfileIdOrderByDueAtAsc(Long tenantId, Long customerProfileId);

    Optional<FollowUp> findByIdAndTenantId(Long id, Long tenantId);

    /** Follow-up OPEN đã đến hạn mà chưa gửi reminder. */
    @Query("SELECT f FROM FollowUp f WHERE f.status = 'OPEN' AND f.dueAt <= :now AND f.reminderSentAt IS NULL AND f.isDeleted = false")
    List<FollowUp> findDueForReminder(@Param("now") LocalDateTime now);

    /**
     * Claim reminder cho follow-up — chỉ thành công nếu chưa ai claim trước đó.
     * Trả về số row updated (1 = claim thành công, 0 = đã được claim).
     */
    @Modifying
    @Query("UPDATE FollowUp f SET f.reminderSentAt = :now WHERE f.id = :id AND f.reminderSentAt IS NULL")
    int claimReminder(@Param("id") Long id, @Param("now") LocalDateTime now);
}
