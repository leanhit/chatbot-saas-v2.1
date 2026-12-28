package com.chatbot.core.ai.controller;

import com.chatbot.core.ai.dto.AiSuggestionResponse;
import com.chatbot.core.ai.dto.GenerateSuggestionRequest;
import com.chatbot.core.ai.dto.RejectSuggestionRequest;
import com.chatbot.core.ai.model.AiSuggestion;
import com.chatbot.core.ai.service.AiSuggestionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;
import com.chatbot.core.identity.security.CustomUserDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * AI suggestion endpoints for agent assistance (Phase 5).
 * Display-only: suggestions never auto-modify conversations.
 */
@RestController
@RequestMapping("/api/ai/suggestions")
@RequiredArgsConstructor
@Slf4j
public class AiSuggestionController {

    private final AiSuggestionService aiSuggestionService;
    private final com.chatbot.core.ai.mapper.AiMapper aiMapper;
    private final TenantPermissionValidator permissionValidator;

    private void requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(
                    ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access AI suggestions");
        }
    }

    private void requireAgentOwnerOrSupervisor(
            GenerateSuggestionRequest request,
            CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getUser() == null) {
            throw new InsufficientPermissionException(
                    ErrorCode.USER_NOT_AUTHENTICATED, "User not authenticated");
        }
        Long tenantId = TenantContext.getTenantId();
        String email = currentUser.getUser().getEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(
                    ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can generate AI suggestions");
        }
        Long currentUserId = currentUser.getUser().getId();
        // Contract: frontend (AiAssistantPanel.vue) sends authStore.user.id as request.agentId.
        // Tenant role (OWNER/EDITOR) is independent of SystemRole.
        if (request.agentId() != null
                && !request.agentId().equals(currentUserId)
                && !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(
                    ErrorCode.INSUFFICIENT_PERMISSION,
                    "Cannot generate AI suggestions for another agent");
        }
    }

    @PostMapping("/generate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<?>> generateSuggestion(
            @Valid @RequestBody GenerateSuggestionRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        requireAgentOwnerOrSupervisor(request, currentUser);
        var result = aiSuggestionService.generateSuggestion(
            request.conversationId(), request.agentId(), request.tone(), request.language());
        if (result.isPresent()) {
            return ResponseEntity.ok(ApiResponse.success(aiMapper.toResponse(result.get())));
        }
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "status", "unavailable",
            "message", "AI suggestion could not be generated (provider unavailable or no context)")));
    }

    @GetMapping("/conversation/{conversationId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<AiSuggestionResponse>>> getSuggestionsForConversation(@PathVariable Long conversationId) {
        requireActiveMember();
        List<AiSuggestionResponse> suggestions = aiSuggestionService.getSuggestionsForConversation(conversationId)
            .stream().map(aiMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(suggestions));
    }

    @GetMapping("/pending")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<AiSuggestionResponse>>> getPendingSuggestions() {
        requireActiveMember();
        List<AiSuggestionResponse> suggestions = aiSuggestionService.getPendingSuggestions()
            .stream().map(aiMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(suggestions));
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AiSuggestionResponse>> acceptSuggestion(@PathVariable Long id) {
        requireActiveMember();
        return aiSuggestionService.acceptSuggestion(id)
            .map(s -> ResponseEntity.ok(ApiResponse.success(aiMapper.toResponse(s))))
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AiSuggestionResponse>> rejectSuggestion(@PathVariable Long id,
                                              @RequestBody(required = false) RejectSuggestionRequest request) {
        requireActiveMember();
        String note = request != null ? request.note() : null;
        return aiSuggestionService.rejectSuggestion(id, note)
            .map(s -> ResponseEntity.ok(ApiResponse.success(aiMapper.toResponse(s))))
            .orElse(ResponseEntity.notFound().build());
    }
}
