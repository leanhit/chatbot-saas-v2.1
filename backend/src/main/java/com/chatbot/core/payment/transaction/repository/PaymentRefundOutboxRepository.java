package com.chatbot.core.payment.transaction.repository;

import com.chatbot.core.payment.transaction.model.PaymentRefundOutbox;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRefundOutboxRepository extends JpaRepository<PaymentRefundOutbox, UUID> {

    Optional<PaymentRefundOutbox> findByPaymentReferenceCode(String paymentReferenceCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PaymentRefundOutbox o WHERE o.id = :id")
    Optional<PaymentRefundOutbox> findByIdWithLock(@Param("id") UUID id);

    List<PaymentRefundOutbox> findTop10ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(
        String status, LocalDateTime nextAttemptAt);
}
