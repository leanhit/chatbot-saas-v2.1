package com.chatbot.spokes.social.controller;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.spokes.social.dto.SocialChannelAccountDtos.*;
import com.chatbot.spokes.social.service.SocialChannelAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/social/accounts")
@RequiredArgsConstructor
public class SocialChannelAccountController {

    private final SocialChannelAccountService service;
    private final TenantPermissionValidator permissionValidator;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<Response>>> list(Principal principal) {
        requireActiveMember(principal);
        return ResponseEntity.ok(ApiResponse.success(service.list()));
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Response>> create(
            @Valid @RequestBody CreateRequest request, Principal principal) {
        requireOwnerOrEditor(principal);
        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(service.create(request)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/{id}/rotate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Response>> rotate(
            @PathVariable UUID id,
            @Valid @RequestBody RotateRequest request,
            Principal principal) {
        requireOwnerOrEditor(principal);
        try {
            return ResponseEntity.ok(ApiResponse.success(service.rotate(id, request)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/{id}/revoke")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> revoke(
            @PathVariable UUID id, Principal principal) {
        requireOwnerOrEditor(principal);
        return service.revoke(id)
                ? ResponseEntity.ok(ApiResponse.success(null, "Account revoked"))
                : ResponseEntity.notFound().build();
    }

    private void requireActiveMember(Principal principal) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null
                || principal == null
                || !permissionValidator.isActiveMember(tenantId, principal.getName())) {
            throw new InsufficientPermissionException("You are not an active member of this tenant");
        }
    }

    private void requireOwnerOrEditor(Principal principal) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null
                || principal == null
                || !permissionValidator.isOwnerOrEditor(tenantId, principal.getName())) {
            throw new InsufficientPermissionException("Only OWNER or EDITOR can manage social accounts");
        }
    }
}
