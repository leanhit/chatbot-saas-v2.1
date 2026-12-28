package com.chatbot.spokes.facebook.menu.controller;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.exceptions.ErrorCode;
import com.chatbot.spokes.facebook.menu.dto.FacebookPersistentMenuRequest;
import com.chatbot.spokes.facebook.menu.service.FacebookPersistentMenuService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/connection/facebook")
public class FacebookPersistentMenuController {

    private final FacebookPersistentMenuService menuService;
    private final TenantPermissionValidator permissionValidator;

    public FacebookPersistentMenuController(
            FacebookPersistentMenuService menuService,
            TenantPermissionValidator permissionValidator) {
        this.menuService = menuService;
        this.permissionValidator = permissionValidator;
    }

    @PutMapping("/{connectionId}/persistent-menu")
    public ResponseEntity<ApiResponse<String>> setPersistentMenu(
            @PathVariable UUID connectionId,
            @Valid @RequestBody FacebookPersistentMenuRequest request) {
        requireOwnerOrEditor();
        menuService.setMenu(connectionId, request);
        return ResponseEntity.ok(ApiResponse.success("Persistent menu updated"));
    }

    @DeleteMapping("/{connectionId}/persistent-menu")
    public ResponseEntity<ApiResponse<String>> deletePersistentMenu(
            @PathVariable UUID connectionId) {
        requireOwnerOrEditor();
        menuService.deleteMenu(connectionId);
        return ResponseEntity.ok(ApiResponse.success("Persistent menu removed"));
    }

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null
                || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(
                    ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can manage persistent menu");
        }
    }
}
