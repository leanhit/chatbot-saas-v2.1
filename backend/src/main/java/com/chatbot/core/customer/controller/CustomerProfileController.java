package com.chatbot.core.customer.controller;

import com.chatbot.core.customer.dto.*;
import com.chatbot.core.customer.model.CustomerNote;
import com.chatbot.core.customer.service.CustomerNoteService;
import com.chatbot.core.customer.service.CustomerProfileService;
import com.chatbot.core.customer.service.CustomerSegmentationService;
import com.chatbot.core.customer.service.CustomerTimelineService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/customer/profiles")
@RequiredArgsConstructor
@Slf4j
public class CustomerProfileController {

    private final CustomerProfileService customerProfileService;
    private final CustomerNoteService customerNoteService;
    private final CustomerTimelineService customerTimelineService;
    private final CustomerSegmentationService customerSegmentationService;
    private final TenantPermissionValidator permissionValidator;
    private final com.chatbot.core.customer.mapper.CustomerNoteMapper customerNoteMapper;

    private String requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owners and editors can perform this action");
        }
        return email;
    }

    private Long requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access customer profiles");
        }
        return tenantId;
    }

    private void requireTenantContext() {
        if (TenantContext.getTenantId() == null) {
            throw new InsufficientPermissionException(
                    ErrorCode.CANNOT_ACCESS_TENANT, "Tenant context is required");
        }
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CustomerProfileResponse>> createCustomerProfile(@Valid @RequestBody CreateCustomerProfileRequest request) {
        requireOwnerOrEditor();
        requireTenantContext();
        Long tenantId = TenantContext.getTenantId();
        CustomerProfileResponse created = customerProfileService.createCustomerProfile(request, tenantId);
        return ResponseEntity.ok(ApiResponse.success(created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CustomerProfileResponse>> getCustomerProfile(@PathVariable Long id) {
        Long tenantId = requireActiveMember();
        CustomerProfileResponse profile = customerProfileService.getCustomerProfileById(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(profile));
    }

    @GetMapping("/external/{externalId}")
    public ResponseEntity<ApiResponse<CustomerProfileResponse>> getCustomerProfileByExternalId(@PathVariable String externalId) {
        Long tenantId = requireActiveMember();
        CustomerProfileResponse profile = customerProfileService.getCustomerProfileByExternalId(externalId, tenantId);
        return ResponseEntity.ok(ApiResponse.success(profile));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CustomerProfileResponse>>> getAllCustomerProfiles() {
        Long tenantId = requireActiveMember();
        List<CustomerProfileResponse> profiles = customerProfileService.getAllCustomerProfiles(tenantId);
        return ResponseEntity.ok(ApiResponse.success(profiles));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<ApiResponse<List<CustomerProfileResponse>>> getCustomerProfilesByStatus(@PathVariable String status) {
        Long tenantId = requireActiveMember();
        List<CustomerProfileResponse> profiles = customerProfileService.getCustomerProfilesByStatus(tenantId, status);
        return ResponseEntity.ok(ApiResponse.success(profiles));
    }

    @GetMapping("/tier/{tier}")
    public ResponseEntity<ApiResponse<List<CustomerProfileResponse>>> getCustomerProfilesByTier(@PathVariable String tier) {
        Long tenantId = requireActiveMember();
        List<CustomerProfileResponse> profiles = customerProfileService.getCustomerProfilesByTier(tenantId, tier);
        return ResponseEntity.ok(ApiResponse.success(profiles));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CustomerProfileResponse>> updateCustomerProfile(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCustomerProfileRequest request) {
        requireOwnerOrEditor();
        requireTenantContext();
        Long tenantId = TenantContext.getTenantId();
        CustomerProfileResponse updated = customerProfileService.updateCustomerProfile(id, request, tenantId);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @PatchMapping("/{id}/stage")
    public ResponseEntity<ApiResponse<CustomerProfileResponse>> updateCustomerPipelineStage(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCustomerStageRequest request) {
        String actorEmail = requireOwnerOrEditor();
        CustomerProfileResponse updated = customerProfileService.updatePipelineStage(
                id, request, TenantContext.getTenantId(), actorEmail);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustomerProfile(@PathVariable Long id) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        customerProfileService.deleteCustomerProfile(id, tenantId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/anonymize")
    public ResponseEntity<ApiResponse<CustomerProfileResponse>> anonymizeCustomerProfile(@PathVariable Long id) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        CustomerProfileResponse anonymized = customerProfileService.anonymizeCustomerProfile(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(anonymized));
    }

    /** Export toàn bộ customer profiles của tenant ra CSV (Epic 2.6). */
    @GetMapping("/export.csv")
    public ResponseEntity<String> exportAllCustomersCsv() {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        String csv = customerProfileService.exportAllCustomersCsv(tenantId);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=customers-" + tenantId + ".csv")
                .contentType(org.springframework.http.MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    @GetMapping("/{id}/export")
    public ResponseEntity<ApiResponse<Map<String, Object>>> exportCustomerData(@PathVariable Long id) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        Map<String, Object> export = customerProfileService.exportCustomerData(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(export));
    }

    @PostMapping("/{id}/stats")
    public ResponseEntity<Void> updateConversationStats(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStatsRequest request) {
        Long tenantId = requireActiveMember();
        customerProfileService.updateConversationStats(
                id, tenantId, request.messageCount(), request.responseTimeSeconds());
        // Phase 4: auto-upgrade tier after stats change (never downgrades)
        try {
            customerSegmentationService.recalculateTier(id, tenantId, false);
        } catch (Exception e) {
            log.warn("[Segmentation] Auto-recalc failed for customer {}: {}", id, e.getMessage());
        }
        return ResponseEntity.ok().build();
    }

    // ===== Phase 4: Timeline =====

    @GetMapping("/{id}/timeline")
    public ResponseEntity<ApiResponse<List<TimelineEventResponse>>> getCustomerTimeline(@PathVariable Long id) {
        Long tenantId = requireActiveMember();
        List<TimelineEventResponse> timeline = customerTimelineService.getTimeline(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(timeline));
    }

    // ===== Phase 4: Notes =====

    @GetMapping("/{id}/notes")
    public ResponseEntity<ApiResponse<List<CustomerNoteResponse>>> getCustomerNotes(@PathVariable Long id) {
        Long tenantId = requireActiveMember();
        List<CustomerNoteResponse> notes = customerNoteService.getNotesForCustomer(id, tenantId)
            .stream().map(customerNoteMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(notes));
    }

    @PostMapping("/{id}/notes")
    public ResponseEntity<ApiResponse<CustomerNoteResponse>> createCustomerNote(
            @PathVariable Long id,
            @Valid @RequestBody CreateCustomerNoteRequest request) {
        Long tenantId = requireActiveMember();
        CustomerNote note = customerNoteService.createNote(
            id, request.content(), request.authorId(), request.authorName(), tenantId);
        return ResponseEntity.ok(ApiResponse.success(customerNoteMapper.toResponse(note)));
    }

    @DeleteMapping("/notes/{noteId}")
    public ResponseEntity<Void> deleteCustomerNote(@PathVariable Long noteId) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        customerNoteService.deleteNote(noteId, tenantId);
        return ResponseEntity.ok().build();
    }

    // ===== Phase 4: Segmentation =====

    @PostMapping("/{id}/recalculate-tier")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recalculateTier(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean force) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        try {
            var profile = customerSegmentationService.recalculateTier(id, tenantId, force);
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "id", profile.getId(),
                "tier", profile.getTier() != null ? profile.getTier().name() : null)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(ApiResponse.error("Request failed"));
        }
    }

    @PostMapping("/recalculate-tiers")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recalculateAllTiers(
            @RequestParam(defaultValue = "false") boolean force) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        int changed = customerSegmentationService.recalculateAllForTenant(tenantId, force);
        return ResponseEntity.ok(ApiResponse.success(Map.of("changed", changed)));
    }
}
