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
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.tenant.exception.InsufficientPermissionException;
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

    private void requireAgentOwnerOrSupervisor(
            GenerateSuggestionRequest request,
            CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getUser() == null) {
            throw new InsufficientPermissionException(
                    ErrorCode.USER_NOT_AUTHENTICATED, "User not authenticated");
        }
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new InsufficientPermissionException(
                    ErrorCode.CANNOT_ACCESS_TENANT, "Tenant context required");
        }
        Long currentUserId = currentUser.getUser().getId();
        // Contract: frontend (AiAssistantPanel.vue) sends authStore.user.id as request.agentId
        if (request.agentId() != null
                && !request.agentId().equals(currentUserId)
                && !permissionValidator.isAdmin(currentUser.getUser().getEmail())) {
            throw new InsufficientPermissionException(
                    ErrorCode.INSUFFICIENT_PERMISSION,
                    "Cannot generate AI suggestions for another agent");
        }
    }

    @PostMapping("/generate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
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
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<AiSuggestionResponse>>> getSuggestionsForConversation(@PathVariable Long conversationId) {
        List<AiSuggestionResponse> suggestions = aiSuggestionService.getSuggestionsForConversation(conversationId)
            .stream().map(aiMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(suggestions));
    }

    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<AiSuggestionResponse>>> getPendingSuggestions() {
        List<AiSuggestionResponse> suggestions = aiSuggestionService.getPendingSuggestions()
            .stream().map(aiMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(suggestions));
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<AiSuggestionResponse>> acceptSuggestion(@PathVariable Long id) {
        return aiSuggestionService.acceptSuggestion(id)
            .map(s -> ResponseEntity.ok(ApiResponse.success(aiMapper.toResponse(s))))
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<AiSuggestionResponse>> rejectSuggestion(@PathVariable Long id,
                                              @RequestBody(required = false) RejectSuggestionRequest request) {
        String note = request != null ? request.note() : null;
        return aiSuggestionService.rejectSuggestion(id, note)
            .map(s -> ResponseEntity.ok(ApiResponse.success(aiMapper.toResponse(s))))
            .orElse(ResponseEntity.notFound().build());
    }
}
