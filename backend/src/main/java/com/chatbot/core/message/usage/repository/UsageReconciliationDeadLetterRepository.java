package com.chatbot.core.message.usage.repository;

import com.chatbot.core.message.usage.model.UsageReconciliationDeadLetter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface UsageReconciliationDeadLetterRepository
        extends JpaRepository<UsageReconciliationDeadLetter, UUID> {

    List<UsageReconciliationDeadLetter> findByStatusInAndNextRetryAtBefore(
            List<UsageReconciliationDeadLetter.Status> statuses,
            LocalDateTime now);

    long countByStatus(UsageReconciliationDeadLetter.Status status);
}
