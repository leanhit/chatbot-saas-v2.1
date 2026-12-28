package com.chatbot.core.tenant.service;

import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.model.TenantWebhook;
import com.chatbot.core.tenant.model.TenantWebhookDelivery;
import com.chatbot.core.tenant.repository.TenantWebhookDeliveryRepository;
import com.chatbot.core.tenant.repository.TenantWebhookRepository;
import com.chatbot.core.kernel.tenant.TenantAccessGuard;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * CRUD for tenant outbound webhook endpoints (conversation events).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TenantWebhookService {

    private final TenantWebhookRepository webhookRepository;
    private final TenantWebhookDeliveryRepository deliveryRepository;
    private final TenantAuditLogService auditLogService;
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;

    private String currentUserEmail() {
        return permissionValidator.getCurrentUserEmail();
    }

    private Long requireTenantId(boolean ownerOrEditor, String action) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        String email = currentUserEmail();
        if (ownerOrEditor) {
            tenantAccessGuard.requireOwnerOrEditor(tenantId, email, action);
        } else {
            tenantAccessGuard.requireActiveMember(tenantId, email, action);
        }
        return tenantId;
    }

    @Transactional(value = "tenantTransactionManager", readOnly = true)
    public List<TenantWebhook> listWebhooks() {
        return webhookRepository.findByTenantIdAndIsActiveTrue(
                requireTenantId(false, "TENANT_WEBHOOK_LIST"));
    }

    @Transactional(value = "tenantTransactionManager")
    public TenantWebhook createWebhook(TenantWebhook webhook) {
        Long tenantId = requireTenantId(true, "TENANT_WEBHOOK_CREATE");
        webhook.setId(null);
        webhook.setTenantId(tenantId);
        if (webhook.getIsActive() == null) {
            webhook.setIsActive(true);
        }
        TenantWebhook saved = webhookRepository.save(webhook);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "TENANT_WEBHOOK_CREATED", "webhookId=" + saved.getId() + ", url=" + saved.getUrl());
        return saved;
    }

    @Transactional(value = "tenantTransactionManager")
    public TenantWebhook updateWebhook(Long id, TenantWebhook updated) {
        Long tenantId = requireTenantId(true, "TENANT_WEBHOOK_UPDATE");
        TenantWebhook existing = webhookRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Webhook not found: " + id));
        existing.setUrl(updated.getUrl());
        if (updated.getSecret() != null) {
            existing.setSecret(updated.getSecret());
        }
        if (updated.getEvents() != null) {
            existing.setEvents(updated.getEvents());
        }
        if (updated.getIsActive() != null) {
            existing.setIsActive(updated.getIsActive());
        }
        TenantWebhook saved = webhookRepository.save(existing);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "TENANT_WEBHOOK_UPDATED", "webhookId=" + id);
        return saved;
    }

    @Transactional(value = "tenantTransactionManager")
    public void deleteWebhook(Long id) {
        Long tenantId = requireTenantId(true, "TENANT_WEBHOOK_DELETE");
        TenantWebhook webhook = webhookRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Webhook not found: " + id));
        webhookRepository.delete(webhook);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "TENANT_WEBHOOK_DELETED", "webhookId=" + id + ", url=" + webhook.getUrl());
    }

    // ===================== DELIVERY MONITORING (DLQ) =====================

    @Transactional(value = "tenantTransactionManager", readOnly = true)
    public List<TenantWebhookDelivery> listDeliveries(TenantWebhookDelivery.Status status, int limit) {
        Long tenantId = requireTenantId(false, "TENANT_WEBHOOK_DELIVERY_LIST");
        int safeLimit = Math.min(Math.max(limit, 1), 200);
        List<TenantWebhookDelivery> deliveries = status == null
                ? deliveryRepository.findByTenantIdOrderByCreatedAtDesc(tenantId)
                : deliveryRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, status);
        return deliveries.size() > safeLimit ? deliveries.subList(0, safeLimit) : deliveries;
    }

    @Transactional(value = "tenantTransactionManager", readOnly = true)
    public java.util.Map<String, Long> deliveryStats() {
        Long tenantId = requireTenantId(false, "TENANT_WEBHOOK_DELIVERY_STATS");
        java.util.Map<String, Long> stats = new java.util.LinkedHashMap<>();
        for (TenantWebhookDelivery.Status s : TenantWebhookDelivery.Status.values()) {
            stats.put(s.name(), deliveryRepository.countByTenantIdAndStatus(tenantId, s));
        }
        return stats;
    }
}
