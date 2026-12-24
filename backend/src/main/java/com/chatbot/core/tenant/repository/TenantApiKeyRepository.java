package com.chatbot.core.tenant.repository;

import com.chatbot.core.tenant.model.TenantApiKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface TenantApiKeyRepository extends JpaRepository<TenantApiKey, Long> {

    Optional<TenantApiKey> findByKeyHash(String keyHash);

    List<TenantApiKey> findByTenantId(Long tenantId);

    Optional<TenantApiKey> findByIdAndTenantId(Long id, Long tenantId);

    @Modifying
    @Transactional(transactionManager = "tenantTransactionManager")
    @Query("update TenantApiKey k set k.usageCount = coalesce(k.usageCount, 0) + 1, "
            + "k.lastUsedAt = CURRENT_TIMESTAMP where k.id = :id")
    int incrementUsage(@Param("id") Long id);
}
