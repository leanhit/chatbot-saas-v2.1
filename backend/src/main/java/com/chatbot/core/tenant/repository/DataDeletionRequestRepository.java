package com.chatbot.core.tenant.repository;

import com.chatbot.core.tenant.model.DataDeletionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface DataDeletionRequestRepository extends JpaRepository<DataDeletionRequest, Long> {

    List<DataDeletionRequest> findByTenantIdOrderByCreatedAtDesc(Long tenantId);

    Optional<DataDeletionRequest> findByIdAndTenantId(Long id, Long tenantId);

    List<DataDeletionRequest> findByStatusAndScheduledAtBefore(DataDeletionRequest.Status status, java.time.LocalDateTime before);

    @Modifying
    @Transactional(value = "tenantTransactionManager")
    @Query("UPDATE DataDeletionRequest r SET r.status = "
            + "com.chatbot.core.tenant.model.DataDeletionRequest.Status.PROCESSING "
            + "WHERE r.id = :id AND r.status IN ("
            + "com.chatbot.core.tenant.model.DataDeletionRequest.Status.PENDING, "
            + "com.chatbot.core.tenant.model.DataDeletionRequest.Status.FAILED)")
    int claimForProcessing(@Param("id") Long id);
}
