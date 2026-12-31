package com.chatbot.core.webchat.repository;

import com.chatbot.core.webchat.model.WebWidgetConnection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WebWidgetConnectionRepository extends JpaRepository<WebWidgetConnection, UUID> {

    Optional<WebWidgetConnection> findByPublicKeyAndIsDeletedFalse(String publicKey);

    List<WebWidgetConnection> findByTenantIdAndIsDeletedFalse(Long tenantId);

    List<WebWidgetConnection> findByTenantId(Long tenantId);

    Optional<WebWidgetConnection> findByIdAndTenantIdAndIsDeletedFalse(UUID id, Long tenantId);

    long countByTenantIdAndIsActiveTrue(Long tenantId);
}
