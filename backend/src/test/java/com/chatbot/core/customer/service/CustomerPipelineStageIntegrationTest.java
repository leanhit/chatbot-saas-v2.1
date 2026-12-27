package com.chatbot.core.customer.service;

import com.chatbot.config.AbstractTestcontainersIntegrationTest;
import com.chatbot.core.customer.dto.UpdateCustomerStageRequest;
import com.chatbot.core.customer.model.CustomerPipelineStage;
import com.chatbot.core.customer.model.CustomerProfile;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.kernel.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CustomerPipelineStageIntegrationTest extends AbstractTestcontainersIntegrationTest {

    private static final Long TENANT_ID = 812347L;

    @Autowired
    private CustomerProfileRepository customerProfileRepository;

    @Autowired
    private CustomerProfileService customerProfileService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(TENANT_ID);
    }

    @AfterEach
    void tearDown() {
        customerProfileRepository.deleteAll(customerProfileRepository.findByTenantId(TENANT_ID));
        TenantContext.clear();
    }

    @Test
    void updateStagePersistsAndRejectsStaleVersion() {
        CustomerProfile profile = CustomerProfile.builder()
                .externalId("pipeline-" + UUID.randomUUID())
                .name("Pipeline Test Customer")
                .status(CustomerProfile.CustomerStatus.ACTIVE)
                .tier(CustomerProfile.CustomerTier.FREE)
                .build();
        profile.setTenantId(TENANT_ID);
        CustomerProfile saved = customerProfileRepository.saveAndFlush(profile);
        Long initialVersion = saved.getVersion();

        var updated = customerProfileService.updatePipelineStage(
                saved.getId(),
                new UpdateCustomerStageRequest(CustomerPipelineStage.CONTACTED, initialVersion, "Initial call"),
                TENANT_ID,
                "pipeline-test@example.com");

        assertEquals("CONTACTED", updated.stage());
        assertTrue(updated.version() > initialVersion);
        assertThrows(ResponseStatusException.class,
                () -> customerProfileService.updatePipelineStage(
                        saved.getId(),
                        new UpdateCustomerStageRequest(CustomerPipelineStage.WON, initialVersion, null),
                        TENANT_ID,
                        "pipeline-test@example.com"));

        CustomerProfile reloaded = customerProfileRepository.findByIdAndTenantId(saved.getId(), TENANT_ID)
                .orElseThrow();
        assertEquals(CustomerPipelineStage.CONTACTED, reloaded.getPipelineStage());
    }
}
