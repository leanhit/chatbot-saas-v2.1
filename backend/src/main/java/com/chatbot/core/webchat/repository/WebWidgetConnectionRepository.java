package com.chatbot.core.webchat.repository;

import com.chatbot.core.webchat.model.WebWidgetConnection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface WebWidgetConnectionRepository extends JpaRepository<WebWidgetConnection, UUID> {

    Optional<WebWidgetConnection> findByPublicKey(String publicKey);

    long countByTenantIdAndIsActiveTrue(Long tenantId);
}
