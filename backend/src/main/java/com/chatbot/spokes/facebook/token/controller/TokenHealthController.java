package com.chatbot.spokes.facebook.token.controller;

import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.dto.PageResponse;
import com.chatbot.spokes.facebook.connection.mapper.FacebookConnectionResponseMapper;
import com.chatbot.spokes.facebook.token.dto.FacebookPageTokenHealth;
import com.chatbot.spokes.facebook.token.service.FacebookTokenManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/facebook/tokens")
public class TokenHealthController {

    private final FacebookTokenManager tokenManager;
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;

    public TokenHealthController(
            FacebookTokenManager tokenManager,
            TenantPermissionValidator permissionValidator,
            TenantAccessGuard tenantAccessGuard) {
        this.tokenManager = tokenManager;
        this.permissionValidator = permissionValidator;
        this.tenantAccessGuard = tenantAccessGuard;
    }

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<PageResponse<FacebookPageTokenHealth>>> getTokenHealth(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long tenantId = authorizedTenant(false, "FACEBOOK_TOKEN_HEALTH_READ");
        if (tenantId == null) {
            return forbidden();
        }
        if (page < 0 || size < 1 || size > 100) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Invalid pagination parameters"));
        }

        Page<FacebookPageTokenHealth> healthPage = tokenManager.getTokenHealth(
                tenantId, PageRequest.of(page, size, Sort.by("pageId").ascending()));
        PageResponse<FacebookPageTokenHealth> health = PageResponse.<FacebookPageTokenHealth>builder()
                .content(healthPage.getContent())
                .page(healthPage.getNumber())
                .size(healthPage.getSize())
                .totalElements(healthPage.getTotalElements())
                .totalPages(healthPage.getTotalPages())
                .first(healthPage.isFirst())
                .last(healthPage.isLast())
                .build();
        return ResponseEntity.ok(ApiResponse.success(health));
    }

    @GetMapping("/status/{pageId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getTokenStatus(@PathVariable String pageId) {
        Long tenantId = authorizedTenant(false, "FACEBOOK_TOKEN_STATUS_READ");
        if (tenantId == null) {
            return forbidden();
        }
        FacebookTokenManager.TokenStatus status = tokenManager.getTokenStatus(tenantId, pageId);

        Map<String, Object> response = new HashMap<>();
        response.put("pageId", pageId);
        response.put("status", status.name());
        response.put("timestamp", System.currentTimeMillis());
        response.put("message", statusMessage(status));
        if (status == FacebookTokenManager.TokenStatus.EXPIRING_SOON
                || status == FacebookTokenManager.TokenStatus.UNKNOWN) {
            response.put("warning", true);
        } else if (status == FacebookTokenManager.TokenStatus.EXPIRED
                || status == FacebookTokenManager.TokenStatus.NOT_FOUND) {
            response.put("error", true);
        }

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/refresh/{pageId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> forceRefreshToken(@PathVariable String pageId) {
        Long tenantId = authorizedTenant(true, "FACEBOOK_TOKEN_REFRESH");
        if (tenantId == null) {
            return forbidden();
        }
        boolean success = tokenManager.forceRefreshToken(tenantId, pageId);

        Map<String, Object> response = new HashMap<>();
        response.put("pageId", pageId);
        response.put("success", success);
        response.put("timestamp", System.currentTimeMillis());
        if (success) {
            response.put("message", "Token successfully refreshed");
            return ResponseEntity.ok(ApiResponse.success(response));
        }
        response.put("message", "Token refresh failed");
        return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", response));
    }

    @GetMapping("/valid/{pageId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getValidToken(@PathVariable String pageId) {
        Long tenantId = authorizedTenant(true, "FACEBOOK_TOKEN_READ");
        if (tenantId == null) {
            return forbidden();
        }
        tokenManager.getValidToken(tenantId, pageId);

        Map<String, Object> response = new HashMap<>();
        response.put("pageId", pageId);
        response.put("token", FacebookConnectionResponseMapper.MASKED_PAGE_ACCESS_TOKEN);
        response.put("timestamp", System.currentTimeMillis());
        response.put("message", "Valid token available (masked for security)");
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    private Long authorizedTenant(boolean systemAdminOnly, String action) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return null;
        }
        String email = permissionValidator.getCurrentUserEmail();
        boolean authorized = systemAdminOnly
                ? tenantAccessGuard.allowAdminBreakGlass(tenantId, email, action)
                : tenantAccessGuard.allowOwnerOrAdminBreakGlass(tenantId, email, action);
        return authorized ? tenantId : null;
    }

    private <T> ResponseEntity<ApiResponse<T>> forbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error("Insufficient permissions"));
    }

    private String statusMessage(FacebookTokenManager.TokenStatus status) {
        return switch (status) {
            case VALID -> "Token is valid and ready to use";
            case EXPIRING_SOON -> "Token is expiring soon and will be refreshed on next use";
            case EXPIRED -> "Token is expired and needs refresh";
            case UNKNOWN -> "Token status unknown - no expiry information available";
            case NOT_FOUND -> "No active connection found for this page";
        };
    }
}
