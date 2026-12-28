package com.chatbot.core.customer.controller;

import com.chatbot.core.customer.dto.AssignCustomerTagsRequest;
import com.chatbot.core.customer.dto.CreateCustomerTagRequest;
import com.chatbot.core.customer.dto.CustomerProfileResponse;
import com.chatbot.core.customer.dto.CustomerTagResponse;
import com.chatbot.core.customer.dto.UpdateCustomerTagRequest;
import com.chatbot.core.customer.mapper.CustomerProfileMapper;
import com.chatbot.core.customer.service.CustomerTagService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;

/**
 * Customer tags CRUD + assign/unassign — tenant-scoped.
 */
@RestController
@RequestMapping("/api/customer-tags")
@RequiredArgsConstructor
@Slf4j
public class CustomerTagController {

    private final CustomerTagService customerTagService;
    private final CustomerProfileMapper customerProfileMapper;
    private final TenantPermissionValidator permissionValidator;

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null
                || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(
                    ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owners and editors can manage customer tags");
        }
    }

    private Long requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null
                || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(
                    ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can view customer tags");
        }
        return tenantId;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CustomerTagResponse>>> list() {
        return ResponseEntity.ok(ApiResponse.success(
                customerTagService.listTags(requireActiveMember())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CustomerTagResponse>> create(@Valid @RequestBody CreateCustomerTagRequest request) {
        requireOwnerOrEditor();
        return ResponseEntity.ok(ApiResponse.success(
                customerTagService.createTag(request, TenantContext.getTenantId())));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CustomerTagResponse>> update(
            @PathVariable Long id, @Valid @RequestBody UpdateCustomerTagRequest request) {
        requireOwnerOrEditor();
        return ResponseEntity.ok(ApiResponse.success(
                customerTagService.updateTag(id, request, TenantContext.getTenantId())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<String>> delete(@PathVariable Long id) {
        requireOwnerOrEditor();
        customerTagService.deleteTag(id, TenantContext.getTenantId());
        return ResponseEntity.ok(ApiResponse.success("Deleted"));
    }

    /** Filter customers theo tag */
    @GetMapping("/{id}/profiles")
    public ResponseEntity<ApiResponse<List<CustomerProfileResponse>>> profilesByTag(@PathVariable Long id) {
        Long tenantId = requireActiveMember();
        List<CustomerProfileResponse> result = customerTagService.getProfilesByTag(id, tenantId)
                .stream().map(customerProfileMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/assign")
    public ResponseEntity<ApiResponse<String>> assign(@Valid @RequestBody AssignCustomerTagsRequest request) {
        requireOwnerOrEditor();
        customerTagService.assignTags(request, TenantContext.getTenantId());
        return ResponseEntity.ok(ApiResponse.success("Tags assigned"));
    }

    @PostMapping("/unassign")
    public ResponseEntity<ApiResponse<String>> unassign(@Valid @RequestBody AssignCustomerTagsRequest request) {
        requireOwnerOrEditor();
        customerTagService.unassignTags(request, TenantContext.getTenantId());
        return ResponseEntity.ok(ApiResponse.success("Tags unassigned"));
    }
}
