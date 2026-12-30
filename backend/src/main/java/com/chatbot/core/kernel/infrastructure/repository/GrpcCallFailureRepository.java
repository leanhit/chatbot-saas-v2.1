package com.chatbot.core.kernel.infrastructure.repository;

import com.chatbot.core.kernel.infrastructure.model.GrpcCallFailure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface GrpcCallFailureRepository extends JpaRepository<GrpcCallFailure, Long> {

    List<GrpcCallFailure> findTop100ByOrderByOccurredAtDesc();

    List<GrpcCallFailure> findTop100ByMethodOrderByOccurredAtDesc(String method);

    @Modifying
    @Transactional("sharedTransactionManager")
    @Query("delete from GrpcCallFailure f where f.occurredAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") LocalDateTime cutoff);
}
