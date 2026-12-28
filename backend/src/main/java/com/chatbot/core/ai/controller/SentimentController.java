package com.chatbot.core.ai.controller;

import com.chatbot.core.ai.dto.SentimentResponse;
import com.chatbot.core.ai.service.SentimentService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;

/**
 * Sentiment endpoints (Phase 5). Display/alert only — no automatic actions.
 */
@RestController
@RequestMapping("/api/ai/sentiment")
@RequiredArgsConstructor
@Slf4j
public class SentimentController {

    private final SentimentService sentimentService;
    private final com.chatbot.core.ai.mapper.AiMapper aiMapper;
    private final TenantPermissionValidator permissionValidator;

    private void requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(
                    ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access sentiment analysis");
        }
    }

    @PostMapping("/score/{conversationId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<?>> scoreConversation(@PathVariable Long conversationId) {
        requireActiveMember();
        var result = sentimentService.scoreConversation(conversationId);
        if (result.isPresent()) {
            return ResponseEntity.ok(ApiResponse.success(aiMapper.toResponse(result.get())));
        }
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "status", "unavailable",
            "message", "Sentiment scoring unavailable (no user messages or tenant context missing)")));
    }

    @GetMapping("/conversation/{conversationId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SentimentResponse>> getLatestSentiment(@PathVariable Long conversationId) {
        requireActiveMember();
        return sentimentService.getLatestSentiment(conversationId)
            .map(s -> ResponseEntity.ok(ApiResponse.success(aiMapper.toResponse(s))))
            .orElse(ResponseEntity.notFound().build());
    }
}
