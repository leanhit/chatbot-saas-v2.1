package com.chatbot.core.tenant.mapper;

import com.chatbot.core.tenant.dto.TenantApiKeyResponse;
import com.chatbot.core.tenant.dto.CreateTenantRequest;
import com.chatbot.core.tenant.dto.TenantDetailResponse;
import com.chatbot.core.tenant.dto.TenantResponse;
import com.chatbot.core.tenant.dto.TenantWebhookDeliveryResponse;
import com.chatbot.core.tenant.dto.TenantWebhookResponse;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.model.TenantApiKey;
import com.chatbot.core.tenant.model.TenantStatus;
import com.chatbot.core.tenant.model.TenantVisibility;
import com.chatbot.core.tenant.model.TenantWebhook;
import com.chatbot.core.tenant.model.TenantWebhookDelivery;
import com.chatbot.core.tenant.profile.dto.TenantProfileResponse;
import com.chatbot.core.tenant.profile.model.TenantProfile;
import com.chatbot.shared.address.dto.AddressDetailResponse;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TenantMapperContractTest {

    @Test
    void mapsTenantAndProfileContractWithoutNullTenantFailure() {
        LocalDateTime expiresAt = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 1, 3, 4, 5);
        Tenant tenant = Tenant.builder()
                .id(10L)
                .tenantKey("tenant-key")
                .name("Acme")
                .status(TenantStatus.ACTIVE)
                .visibility(TenantVisibility.PRIVATE)
                .expiresAt(expiresAt)
                .currentPackageId("pro")
                .build();
        tenant.setCreatedAt(createdAt);

        TenantProfile profile = TenantProfile.builder()
                .logoUrl("https://example.test/logo.png")
                .contactEmail("tenant@example.test")
                .contactPhone("+84000")
                .website("https://example.test")
                .build();

        TenantMapper tenantMapper = new TenantMapper();
        TenantResponse response = tenantMapper.toResponseWithProfile(tenant, profile);

        assertEquals(10L, response.id());
        assertEquals("tenant-key", response.tenantKey());
        assertEquals("Acme", response.name());
        assertEquals(TenantStatus.ACTIVE, response.status());
        assertEquals(TenantVisibility.PRIVATE, response.visibility());
        assertEquals("pro", response.currentPackageId());
        assertEquals("pro", response.currentPackageName());
        assertEquals("https://example.test/logo.png", response.logoUrl());
        assertEquals("tenant@example.test", response.contactEmail());
        assertEquals("+84000", response.contactPhone());
        assertEquals("https://example.test", response.website());
        assertNull(tenantMapper.toResponse(null));
        assertNull(tenantMapper.toResponseWithProfile(null, profile));
    }

    @Test
    void createTenantRequestRequiresNameAndDefaultsVisibilityToPublic() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().validate(
                    CreateTenantRequest.builder().name(" ").build());
            assertEquals(1, violations.size());
            assertEquals("name", violations.iterator().next().getPropertyPath().toString());
        }

        Tenant tenant = new TenantMapper().toEntity(
                CreateTenantRequest.builder().name("Acme").build(),
                30);
        assertEquals(TenantVisibility.PUBLIC, tenant.getVisibility());
    }

    @Test
    void mapsTenantDetailAndSelectsFirstAddress() {
        TenantResponse tenant = TenantResponse.builder()
                .id(10L)
                .tenantKey("tenant-key")
                .name("Acme")
                .status(TenantStatus.ACTIVE)
                .visibility(TenantVisibility.PUBLIC)
                .currentPackageId("pro")
                .currentPackageName("Pro")
                .build();
        TenantProfileResponse profile = TenantProfileResponse.builder()
                .tenantId(10L)
                .contactEmail("tenant@example.test")
                .build();
        AddressDetailResponse address = AddressDetailResponse.builder()
                .id(21L)
                .fullAddress("Hanoi")
                .build();

        TenantDetailResponse detail = new TenantDetailMapper()
                .toResponse(tenant, profile, List.of(address));

        assertEquals(10L, detail.id());
        assertEquals("tenant-key", detail.tenantKey());
        assertEquals(profile, detail.profile());
        assertEquals(address, detail.address());
        assertEquals("Pro", detail.currentPackageName());
        assertNull(new TenantDetailMapper().toResponse(null, profile, address));
    }

    @Test
    void mapsApiKeyAndWebhookWithoutSecretExposure() {
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 1, 3, 4, 5);
        TenantApiKey apiKey = TenantApiKey.builder()
                .id(31L)
                .tenantId(10L)
                .name("Automation")
                .keyPrefix("tka_live_")
                .role(TenantApiKey.KeyRole.EDITOR)
                .isActive(true)
                .usageCount(4L)
                .createdBy("admin")
                .build();
        apiKey.setCreatedAt(createdAt);
        apiKey.setKeyHash("never-expose-hash");

        TenantApiKeyResponse apiKeyResponse = new TenantApiKeyMapper().toResponse(apiKey);
        assertEquals(31L, apiKeyResponse.id());
        assertEquals("EDITOR", apiKeyResponse.role());
        assertEquals(true, apiKeyResponse.isActive());
        assertEquals(4L, apiKeyResponse.usageCount());
        assertNull(new TenantApiKeyMapper().toResponse(null));

        TenantWebhook webhook = TenantWebhook.builder()
                .id(41L)
                .tenantId(10L)
                .url("https://example.test/webhook")
                .events("conversation.updated")
                .isActive(true)
                .createdBy("admin")
                .build();
        webhook.setCreatedAt(createdAt);
        webhook.setSecret("never-expose-secret");

        TenantWebhookMapper webhookMapper = new TenantWebhookMapper();
        TenantWebhookResponse webhookResponse = webhookMapper.toResponse(webhook);
        assertEquals(41L, webhookResponse.id());
        assertEquals("conversation.updated", webhookResponse.events());

        TenantWebhookDelivery delivery = TenantWebhookDelivery.builder()
                .id(51L)
                .tenantId(10L)
                .webhookId(41L)
                .eventType("conversation.updated")
                .conversationId(61L)
                .deliveryKey("delivery-key")
                .payload("{\"ok\":true}")
                .status(TenantWebhookDelivery.Status.DELIVERED)
                .attempts(1)
                .lastError(null)
                .build();
        delivery.setCreatedAt(createdAt);

        TenantWebhookDeliveryResponse deliveryResponse = webhookMapper.toResponse(delivery);
        assertEquals(51L, deliveryResponse.id());
        assertEquals("DELIVERED", deliveryResponse.status());
        assertEquals(61L, deliveryResponse.conversationId());
        assertNull(webhookMapper.toResponse((TenantWebhook) null));
        assertNull(webhookMapper.toResponse((TenantWebhookDelivery) null));
    }
}
