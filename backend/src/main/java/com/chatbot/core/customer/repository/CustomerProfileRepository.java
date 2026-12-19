package com.chatbot.core.customer.repository;

import com.chatbot.core.customer.model.CustomerProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, Long> {

    Optional<CustomerProfile> findByExternalIdAndTenantId(String externalId, Long tenantId);

    Optional<CustomerProfile> findByIdAndTenantId(Long id, Long tenantId);

    List<CustomerProfile> findByTenantId(Long tenantId);

    List<CustomerProfile> findByTenantIdAndStatus(Long tenantId, CustomerProfile.CustomerStatus status);

    List<CustomerProfile> findByTenantIdAndTier(Long tenantId, CustomerProfile.CustomerTier tier);

    boolean existsByExternalIdAndTenantId(String externalId, Long tenantId);

    boolean existsByIdAndTenantId(Long id, Long tenantId);

    // CRM-lite: filter customers by tag
    List<CustomerProfile> findByCustomerTagsIdAndTenantId(Long tagId, Long tenantId);

    // CRM report: đếm customer theo pipeline stage (snapshot hiện tại)
    @Query("SELECT p.pipelineStage, COUNT(p) FROM CustomerProfile p WHERE p.tenantId = :tenantId AND p.isDeleted = false GROUP BY p.pipelineStage")
    List<Object[]> countByPipelineStage(@Param("tenantId") Long tenantId);
}
