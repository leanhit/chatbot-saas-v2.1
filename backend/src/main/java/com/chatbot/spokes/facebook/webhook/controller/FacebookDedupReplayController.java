package com.chatbot.spokes.facebook.webhook.controller;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.TenantAccessGuard;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.exceptions.ErrorCode;
import com.chatbot.spokes.facebook.webhook.dto.FacebookDedupReplayRequest;
import com.chatbot.spokes.facebook.webhook.service.FacebookDedupReplayService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/facebook/webhook/dedup")
@RequiredArgsConstructor
public class FacebookDedupReplayController {

    private final FacebookDedupReplayService replayService;
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;

    @PostMapping("/replay")
    public ResponseEntity<ApiResponse<Boolean>> replay(
            @Valid @RequestBody FacebookDedupReplayRequest request) {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null
                || !tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                        tenantId, email, "FACEBOOK_WEBHOOK_DEDUP_REPLAY")) {
            throw new InsufficientPermissionException(
                    ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or system admin can replay Facebook events");
        }

        boolean reset = replayService.resetForReplay(
                request.pageId(), request.mid());
        if (!reset) {
            return ResponseEntity.ok(ApiResponse.success(
                    false, "Dedup record was not eligible for replay"));
        }
        return ResponseEntity.ok(ApiResponse.success(
                true, "Dedup record reset; redelivery can reclaim it"));
    }
}
