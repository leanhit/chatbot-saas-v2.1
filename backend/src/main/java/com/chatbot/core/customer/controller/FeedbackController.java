package com.chatbot.core.customer.controller;

import com.chatbot.core.customer.dto.*;
import com.chatbot.core.customer.service.FeedbackService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/customer/feedback")
@RequiredArgsConstructor
@Slf4j
public class FeedbackController {

    private final FeedbackService feedbackService;
    private final TenantPermissionValidator permissionValidator;

    private Long requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access feedback");
        }
        return tenantId;
    }

    private String requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owners and editors can modify feedback");
        }
        return email;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FeedbackResponse>> createFeedback(@Valid @RequestBody CreateFeedbackRequest request) {
        Long tenantId = requireActiveMember();
        FeedbackResponse created = feedbackService.createFeedback(request, tenantId);
        return ResponseEntity.ok(ApiResponse.success(created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FeedbackResponse>> getFeedback(@PathVariable Long id) {
        Long tenantId = requireActiveMember();
        FeedbackResponse feedback = feedbackService.getFeedbackById(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(feedback));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<FeedbackResponse>>> getAllFeedback() {
        Long tenantId = requireActiveMember();
        List<FeedbackResponse> feedbackList = feedbackService.getAllFeedback(tenantId);
        return ResponseEntity.ok(ApiResponse.success(feedbackList));
    }

    @GetMapping("/customer/{customerProfileId}")
    public ResponseEntity<ApiResponse<List<FeedbackResponse>>> getFeedbackByCustomer(@PathVariable Long customerProfileId) {
        Long tenantId = requireActiveMember();
        List<FeedbackResponse> feedbackList = feedbackService.getFeedbackByCustomerProfile(customerProfileId, tenantId);
        return ResponseEntity.ok(ApiResponse.success(feedbackList));
    }

    @GetMapping("/conversation/{conversationId}")
    public ResponseEntity<ApiResponse<List<FeedbackResponse>>> getFeedbackByConversation(@PathVariable Long conversationId) {
        Long tenantId = requireActiveMember();
        List<FeedbackResponse> feedbackList = feedbackService.getFeedbackByConversation(conversationId, tenantId);
        return ResponseEntity.ok(ApiResponse.success(feedbackList));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<ApiResponse<List<FeedbackResponse>>> getFeedbackByStatus(@PathVariable String status) {
        Long tenantId = requireActiveMember();
        List<FeedbackResponse> feedbackList = feedbackService.getFeedbackByStatus(tenantId, status);
        return ResponseEntity.ok(ApiResponse.success(feedbackList));
    }

    @GetMapping("/type/{type}")
    public ResponseEntity<ApiResponse<List<FeedbackResponse>>> getFeedbackByType(@PathVariable String type) {
        Long tenantId = requireActiveMember();
        List<FeedbackResponse> feedbackList = feedbackService.getFeedbackByType(tenantId, type);
        return ResponseEntity.ok(ApiResponse.success(feedbackList));
    }

    @GetMapping("/date-range")
    public ResponseEntity<ApiResponse<List<FeedbackResponse>>> getFeedbackByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        Long tenantId = requireActiveMember();
        List<FeedbackResponse> feedbackList = feedbackService.getFeedbackByDateRange(tenantId, startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(feedbackList));
    }

    @GetMapping("/recent")
    public ResponseEntity<ApiResponse<List<FeedbackResponse>>> getRecentFeedback(@RequestParam(defaultValue = "10") int limit) {
        Long tenantId = requireActiveMember();
        List<FeedbackResponse> feedbackList = feedbackService.getRecentFeedback(tenantId, limit);
        return ResponseEntity.ok(ApiResponse.success(feedbackList));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<FeedbackResponse>> updateFeedback(
            @PathVariable Long id,
            @Valid @RequestBody UpdateFeedbackRequest request) {
        String reviewedBy = requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        FeedbackResponse updated = feedbackService.updateFeedback(id, request, tenantId, reviewedBy);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFeedback(@PathVariable Long id) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        feedbackService.deleteFeedback(id, tenantId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/customer/{customerProfileId}/satisfaction")
    public ResponseEntity<Void> updateCustomerSatisfaction(@PathVariable Long customerProfileId) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        feedbackService.updateCustomerSatisfactionScore(customerProfileId, tenantId);
        return ResponseEntity.ok().build();
    }
}
