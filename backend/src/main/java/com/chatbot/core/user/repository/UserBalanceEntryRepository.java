package com.chatbot.core.user.repository;

import com.chatbot.core.user.model.UserBalanceEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserBalanceEntryRepository extends JpaRepository<UserBalanceEntry, Long> {
    boolean existsByPaymentReferenceAndOperation(String paymentReference, String operation);
    Optional<UserBalanceEntry> findByPaymentReferenceAndOperation(
        String paymentReference, String operation);
}
