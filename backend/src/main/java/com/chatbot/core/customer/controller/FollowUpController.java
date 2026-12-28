package com.chatbot.core.customer.controller;

import com.chatbot.core.customer.dto.CreateFollowUpRequest;
import com.chatbot.core.customer.dto.FollowUpResponse;
import com.chatbot.core.customer.dto.UpdateFollowUpRequest;
import com.chatbot.core.customer.model.FollowUpStatus;
import com.chatbot.core.customer.service.FollowUpService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.exceptions.ErrorCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Follow-up tasks — tenant-scoped. Mọi active member của tenant đều có thể
 * tạo/cập nhật/complete task (đây là workflow hằng ngày của agent).
 */
@RestController
@RequestMapping("/api/follow-ups")
@RequiredArgsConstructor
@Slf4j
public class FollowUpController {

    private final FollowUpService followUpService;
    private final TenantPermissionValidator permissionValidator;

    private void requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email;
        try {
            email = permissionValidator.getCurrentUserEmail();
        } catch (Exception e) {
            throw new InsufficientPermissionException(ErrorCode.USER_NOT_AUTHENTICATED,
                    "User not authenticated");
        }
        if (tenantId == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only active tenant members can manage follow-ups");
        }
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<FollowUpResponse>>> list(
            @RequestParam(required = false) Long customerProfileId,
            @RequestParam(required = false) FollowUpStatus status) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(
                followUpService.list(TenantContext.getTenantId(), customerProfileId, status)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FollowUpResponse>> get(@PathVariable Long id) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(
                followUpService.getById(id, TenantContext.getTenantId())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FollowUpResponse>> create(@Valid @RequestBody CreateFollowUpRequest request) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(
                followUpService.create(request, TenantContext.getTenantId())));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<FollowUpResponse>> update(
            @PathVariable Long id, @Valid @RequestBody UpdateFollowUpRequest request) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(
                followUpService.update(id, request, TenantContext.getTenantId())));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<FollowUpResponse>> complete(@PathVariable Long id) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(
                followUpService.complete(id, TenantContext.getTenantId())));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<FollowUpResponse>> cancel(@PathVariable Long id) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(
                followUpService.cancel(id, TenantContext.getTenantId())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<String>> delete(@PathVariable Long id) {
        requireActiveMember();
        followUpService.delete(id, TenantContext.getTenantId());
        return ResponseEntity.ok(ApiResponse.success("Deleted"));
    }
}
