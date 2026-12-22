package com.chatbot.core.payment.gateway.repository;

import com.chatbot.core.payment.gateway.model.WebhookDeliveryOutbox;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface WebhookDeliveryOutboxRepository extends JpaRepository<WebhookDeliveryOutbox, UUID> {

    List<WebhookDeliveryOutbox> findTop5ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(
            String status, LocalDateTime now);

    long countByPaymentReferenceCode(String paymentReferenceCode);

    List<WebhookDeliveryOutbox> findByPaymentReferenceCode(String paymentReferenceCode);

    boolean existsByWebhookIdAndEventTypeAndPaymentReferenceCode(
            Long webhookId, String eventType, String paymentReferenceCode);
}
