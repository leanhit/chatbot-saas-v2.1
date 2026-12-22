package com.chatbot.core.webchat.controller;

import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.service.PackageLimitValidationService;
import com.chatbot.core.webchat.dto.CreateWebWidgetRequest;
import com.chatbot.core.webchat.dto.WebWidgetResponse;
import com.chatbot.core.webchat.mapper.WebChatMapper;
import com.chatbot.core.webchat.model.WebWidgetConnection;
import com.chatbot.core.webchat.repository.WebWidgetConnectionRepository;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import com.chatbot.shared.exceptions.UnauthorizedException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;

/**
 * Admin CRUD cho web widget connections (authenticated, tenant-scoped).
 */
@RestController
@RequestMapping("/api/webchat/admin/connections")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("isAuthenticated()")
public class WebWidgetAdminController {

    private final WebWidgetConnectionRepository repository;
    private final WebChatMapper webChatMapper;
    private final PackageLimitValidationService limitValidationService;
    private final SecureRandom secureRandom = new SecureRandom();

    @GetMapping
    public ResponseEntity<ApiResponse<List<WebWidgetResponse>>> list() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.ok(ApiResponse.success(List.of()));
        }
        List<WebWidgetResponse> result = repository.findByTenantIdAndIsDeletedFalse(tenantId).stream()
                .map(webChatMapper::toWidgetResponse)
                .toList();
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<WebWidgetResponse>> create(@Valid @RequestBody CreateWebWidgetRequest request) {
        if (TenantContext.getTenantId() == null) {
            throw new UnauthorizedException("Tenant context is required to create a web widget");
        }
        limitValidationService.validateChannelConnection(TenantContext.getTenantId(), "WEB");
        WebWidgetConnection connection = WebWidgetConnection.builder()
                .name(request.name())
                .publicKey(generatePublicKey())
                .botId(request.botId())
                .allowedDomains(request.allowedDomains())
                .welcomeMessage(request.welcomeMessage())
                .isActive(true)
                .isEnabled(true)
                .build();
        // ownerId: dùng tenantId làm fallback — PennyBotManager cần ownerId cho context
        connection.setOwnerId("tenant-" + TenantContext.getTenantId());
        WebWidgetConnection saved = repository.save(connection);
        log.info("✅ Created web widget connection {} for tenant {}", saved.getId(), saved.getTenantId());
        return ResponseEntity.ok(ApiResponse.success(webChatMapper.toWidgetResponse(saved)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<WebWidgetResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(
                webChatMapper.toWidgetResponse(findForTenant(id))));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<WebWidgetResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody CreateWebWidgetRequest request) {
        WebWidgetConnection c = findForTenant(id);
        c.setName(request.name());
        c.setBotId(request.botId());
        c.setAllowedDomains(request.allowedDomains());
        c.setWelcomeMessage(request.welcomeMessage());
        return ResponseEntity.ok(ApiResponse.success(webChatMapper.toWidgetResponse(repository.save(c))));
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<ApiResponse<WebWidgetResponse>> toggle(@PathVariable UUID id) {
        WebWidgetConnection c = findForTenant(id);
        c.setIsEnabled(!Boolean.TRUE.equals(c.getIsEnabled()));
        return ResponseEntity.ok(ApiResponse.success(webChatMapper.toWidgetResponse(repository.save(c))));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<String>> delete(@PathVariable UUID id) {
        WebWidgetConnection c = findForTenant(id);
        c.softDelete();
        repository.save(c);
        return ResponseEntity.ok(ApiResponse.success("Deleted"));
    }

    private WebWidgetConnection findForTenant(UUID id) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new ResourceNotFoundException("Web widget not found");
        }
        return repository.findByIdAndTenantIdAndIsDeletedFalse(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Web widget not found"));
    }

    private String generatePublicKey() {
        byte[] bytes = new byte[24];
        secureRandom.nextBytes(bytes);
        StringBuilder sb = new StringBuilder("ww_");
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
