package com.chatbot.core.tenant.controller;

import com.chatbot.core.tenant.dto.TenantWebhookDeliveryResponse;
import com.chatbot.core.tenant.dto.TenantWebhookRequest;
import com.chatbot.core.tenant.dto.TenantWebhookResponse;
import com.chatbot.core.tenant.model.TenantWebhook;
import com.chatbot.core.tenant.model.TenantWebhookDelivery;
import com.chatbot.core.tenant.service.TenantWebhookService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

/**
 * Tenant outbound webhook management (conversation events).
 */
@RestController
@RequestMapping("/api/tenant/webhooks")
@RequiredArgsConstructor
public class TenantWebhookController {

    private final TenantWebhookService webhookService;
    private final com.chatbot.core.tenant.mapper.TenantWebhookMapper tenantWebhookMapper;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'OWNER', 'EDITOR')")
    public ResponseEntity<ApiResponse<List<TenantWebhookResponse>>> listWebhooks() {
        return ResponseEntity.ok(ApiResponse.success(webhookService.listWebhooks().stream()
                .map(tenantWebhookMapper::toResponse).toList()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'OWNER', 'EDITOR')")
    public ResponseEntity<ApiResponse<TenantWebhookResponse>> createWebhook(@Valid @RequestBody TenantWebhookRequest request) {
        return ResponseEntity.ok(ApiResponse.success(tenantWebhookMapper.toResponse(webhookService.createWebhook(toEntity(request)))));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'OWNER', 'EDITOR')")
    public ResponseEntity<ApiResponse<TenantWebhookResponse>> updateWebhook(@PathVariable Long id,
                                                       @Valid @RequestBody TenantWebhookRequest request) {
        return ResponseEntity.ok(ApiResponse.success(tenantWebhookMapper.toResponse(webhookService.updateWebhook(id, toEntity(request)))));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'OWNER')")
    public ResponseEntity<Void> deleteWebhook(@PathVariable Long id) {
        webhookService.deleteWebhook(id);
        return ResponseEntity.noContent().build();
    }

    // ===================== DELIVERY MONITORING (DLQ) =====================

    @GetMapping("/deliveries")
    @PreAuthorize("hasAnyRole('ADMIN', 'OWNER', 'EDITOR')")
    public ResponseEntity<ApiResponse<List<TenantWebhookDeliveryResponse>>> listDeliveries(
            @RequestParam(required = false) TenantWebhookDelivery.Status status,
            @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(ApiResponse.success(webhookService.listDeliveries(status, limit).stream()
                .map(tenantWebhookMapper::toResponse).toList()));
    }

    @GetMapping("/deliveries/stats")
    @PreAuthorize("hasAnyRole('ADMIN', 'OWNER', 'EDITOR')")
    public ResponseEntity<ApiResponse<java.util.Map<String, Long>>> deliveryStats() {
        return ResponseEntity.ok(ApiResponse.success(webhookService.deliveryStats()));
    }

    private TenantWebhook toEntity(TenantWebhookRequest r) {
        TenantWebhook webhook = new TenantWebhook();
        webhook.setUrl(r.url());
        webhook.setSecret(r.secret());
        webhook.setEvents(r.events());
        webhook.setIsActive(r.isActive());
        return webhook;
    }
}
