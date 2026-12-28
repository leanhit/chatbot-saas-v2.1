package com.chatbot.core.tenant.service;

import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.model.TenantWebhook;
import com.chatbot.core.tenant.repository.TenantWebhookDeliveryRepository;
import com.chatbot.core.tenant.repository.TenantWebhookRepository;
import com.chatbot.core.kernel.tenant.TenantAccessGuard;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TenantWebhookServiceTest {

    @Test
    void createWebhookHonorsExplicitInactiveAndDefaultsMissingActiveToTrue() {
        TenantWebhookRepository webhookRepository = mock(TenantWebhookRepository.class);
        when(webhookRepository.save(any(TenantWebhook.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        TenantWebhookService service = new TenantWebhookService(
                webhookRepository,
                mock(TenantWebhookDeliveryRepository.class),
                mock(TenantAuditLogService.class),
                mock(TenantPermissionValidator.class),
                mock(TenantAccessGuard.class));

        TenantContext.setTenantId(7L);
        try {
            TenantWebhook inactive = new TenantWebhook();
            inactive.setUrl("https://example.test/inactive");
            inactive.setIsActive(false);
            assertFalse(service.createWebhook(inactive).getIsActive());

            TenantWebhook defaultActive = new TenantWebhook();
            defaultActive.setUrl("https://example.test/active");
            assertTrue(service.createWebhook(defaultActive).getIsActive());
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    void updateWebhookPreservesOptionalFieldsWhenRequestOmitsThem() {
        TenantWebhookRepository webhookRepository = mock(TenantWebhookRepository.class);
        TenantWebhook existing = new TenantWebhook();
        existing.setId(11L);
        existing.setTenantId(7L);
        existing.setIsActive(false);
        existing.setSecret("existing-secret");
        existing.setEvents("message.created");
        when(webhookRepository.findByIdAndTenantId(11L, 7L)).thenReturn(Optional.of(existing));
        when(webhookRepository.save(any(TenantWebhook.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        TenantWebhookService service = new TenantWebhookService(
                webhookRepository,
                mock(TenantWebhookDeliveryRepository.class),
                mock(TenantAuditLogService.class),
                mock(TenantPermissionValidator.class),
                mock(TenantAccessGuard.class));

        TenantContext.setTenantId(7L);
        try {
            TenantWebhook update = new TenantWebhook();
            update.setUrl("https://example.test/updated");
            update.setIsActive(null);

            TenantWebhook saved = service.updateWebhook(11L, update);

            assertFalse(saved.getIsActive());
            assertEquals("existing-secret", saved.getSecret());
            assertEquals("message.created", saved.getEvents());
            assertEquals("https://example.test/updated", saved.getUrl());
        } finally {
            TenantContext.clear();
        }
    }
}
