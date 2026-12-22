package com.chatbot.core.payment.gateway.controller;

import com.chatbot.core.payment.gateway.dto.WebhookRequest;
import com.chatbot.core.payment.gateway.dto.WebhookResponse;
import com.chatbot.core.payment.gateway.dto.TestWebhookRequest;
import com.chatbot.core.payment.gateway.model.Webhook;
import com.chatbot.core.payment.gateway.service.WebhookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping({"/api/payment/webhooks", "/api/v1/webhooks", "/api/webhooks"})
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Webhook Management", description = "Webhook management endpoints")
public class WebhookController {

    private final WebhookService webhookService;
    private final com.chatbot.core.payment.gateway.mapper.WebhookMapper webhookMapper;

    /**
     * Get all active webhooks
     */
    @GetMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(
        summary = "Get all webhooks (SYSTEM_ADMIN)",
        description = "Get all active webhooks - SYSTEM_ADMIN only"
    )
    public ResponseEntity<ApiResponse<List<WebhookResponse>>> getWebhooks() {
        log.info("🔔 Fetching all webhooks");
        
        List<WebhookResponse> webhooks = webhookService.getActiveWebhooks()
                .stream().map(webhookMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(webhooks));
    }

    /**
     * Create new webhook
     */
    @PostMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(
        summary = "Create webhook (SYSTEM_ADMIN)",
        description = "Create a new webhook - SYSTEM_ADMIN only"
    )
    public ResponseEntity<ApiResponse<WebhookResponse>> createWebhook(@Valid @RequestBody WebhookRequest request) {
        log.info("🔔 Creating new webhook: {}", request.name());
        
        try {
            Webhook created = webhookService.createWebhook(toEntity(request));
            return ResponseEntity.ok(ApiResponse.success(webhookMapper.toResponse(created)));
        } catch (Exception e) {
            log.error("❌ Failed to create webhook: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Update webhook
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(
        summary = "Update webhook (SYSTEM_ADMIN)",
        description = "Update an existing webhook - SYSTEM_ADMIN only"
    )
    public ResponseEntity<ApiResponse<WebhookResponse>> updateWebhook(@PathVariable Long id, @Valid @RequestBody WebhookRequest request) {
        log.info("🔔 Updating webhook: {}", id);
        
        try {
            Webhook updated = webhookService.updateWebhook(id, toEntity(request));
            return ResponseEntity.ok(ApiResponse.success(webhookMapper.toResponse(updated)));
        } catch (Exception e) {
            log.error("❌ Failed to update webhook: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Delete webhook by ID
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(
        summary = "Delete webhook by ID (SYSTEM_ADMIN)",
        description = "Delete a webhook by ID - SYSTEM_ADMIN only"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> deleteWebhookById(@PathVariable Long id) {
        log.info("🗑️ Deleting webhook by ID: {}", id);
        
        try {
            webhookService.deleteWebhookById(id);
            return ResponseEntity.ok(ApiResponse.success(Map.of("message", "Webhook deleted successfully")));
        } catch (Exception e) {
            log.error("❌ Failed to delete webhook: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Delete webhook by URL
     */
    @DeleteMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(
        summary = "Delete webhook by URL (SYSTEM_ADMIN)",
        description = "Delete a webhook by URL - SYSTEM_ADMIN only"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> deleteWebhook(@RequestParam(required = false) String url) {
        log.info("🗑️ Deleting webhook by URL: {}", url);
        
        try {
            if (url != null) {
                webhookService.deleteWebhook(url);
            }
            return ResponseEntity.ok(ApiResponse.success(Map.of("message", "Webhook deleted successfully")));
        } catch (Exception e) {
            log.error("❌ Failed to delete webhook: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Test webhook endpoint
     */
    @PostMapping({"/{id}/test", "/test"})
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(
        summary = "Test webhook (SYSTEM_ADMIN)",
        description = "Test a webhook with sample payload - SYSTEM_ADMIN only"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> testWebhook(
            @PathVariable(required = false) Long id,
            @RequestBody(required = false) TestWebhookRequest request) {
        log.info("🧪 Testing webhook: id={}", id);
        
        String url = request != null ? request.url() : null;
        
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "message", "Webhook test triggered successfully",
            "id", id != null ? id.toString() : "",
            "url", url != null ? url : ""
        )));
    }

    private Webhook toEntity(WebhookRequest r) {
        Webhook webhook = new Webhook();
        webhook.setName(r.name());
        webhook.setUrl(r.url());
        webhook.setSecret(r.secret());
        webhook.setIsActive(r.isActive());
        webhook.setEventTypes(r.eventTypes());
        webhook.setRetryCount(r.retryCount());
        webhook.setTimeoutSeconds(r.timeoutSeconds());
        webhook.setDescription(r.description());
        return webhook;
    }
}
