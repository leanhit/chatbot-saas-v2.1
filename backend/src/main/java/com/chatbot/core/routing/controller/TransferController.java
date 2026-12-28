package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.service.TransferService;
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
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/routing/transfers")
@RequiredArgsConstructor
@Slf4j
public class TransferController {

    private final TransferService transferService;
    private final TenantPermissionValidator permissionValidator;

    private void requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access or handle transfers");
        }
    }

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can perform this transfer action");
        }
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ConversationTransferResponse>> createTransfer(@Valid @RequestBody CreateTransferRequest request) {
        requireActiveMember();
        ConversationTransferResponse transfer = transferService.createTransfer(request);
        return ResponseEntity.ok(ApiResponse.success(transfer));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ConversationTransferResponse>> getTransfer(@PathVariable Long id) {
        requireActiveMember();
        ConversationTransferResponse transfer = transferService.getTransferById(id);
        return ResponseEntity.ok(ApiResponse.success(transfer));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ConversationTransferResponse>>> getAllTransfers() {
        requireActiveMember();
        List<ConversationTransferResponse> transfers = transferService.getAllTransfers();
        return ResponseEntity.ok(ApiResponse.success(transfers));
    }

    @GetMapping("/conversation/{conversationId}")
    public ResponseEntity<ApiResponse<List<ConversationTransferResponse>>> getTransfersByConversation(@PathVariable Long conversationId) {
        requireActiveMember();
        List<ConversationTransferResponse> transfers = transferService.getTransfersByConversation(conversationId);
        return ResponseEntity.ok(ApiResponse.success(transfers));
    }

    @GetMapping("/agent/{agentId}")
    public ResponseEntity<ApiResponse<List<ConversationTransferResponse>>> getTransfersByAgent(@PathVariable Long agentId) {
        requireActiveMember();
        List<ConversationTransferResponse> transfers = transferService.getTransfersByAgent(agentId);
        return ResponseEntity.ok(ApiResponse.success(transfers));
    }

    @GetMapping("/pending")
    public ResponseEntity<ApiResponse<List<ConversationTransferResponse>>> getPendingTransfers() {
        requireActiveMember();
        List<ConversationTransferResponse> transfers = transferService.getPendingTransfers();
        return ResponseEntity.ok(ApiResponse.success(transfers));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<ApiResponse<ConversationTransferResponse>> acceptTransfer(@PathVariable Long id) {
        requireActiveMember();
        ConversationTransferResponse transfer = transferService.acceptTransfer(id);
        return ResponseEntity.ok(ApiResponse.success(transfer));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<ConversationTransferResponse>> rejectTransfer(
            @PathVariable Long id,
            @RequestBody(required = false) RejectTransferRequest request) {
        requireActiveMember();
        String reason = request != null ? request.reason() : null;
        ConversationTransferResponse transfer = transferService.rejectTransfer(id, reason);
        return ResponseEntity.ok(ApiResponse.success(transfer));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<ConversationTransferResponse>> completeTransfer(@PathVariable Long id) {
        requireActiveMember();
        ConversationTransferResponse transfer = transferService.completeTransfer(id);
        return ResponseEntity.ok(ApiResponse.success(transfer));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelTransfer(@PathVariable Long id) {
        requireOwnerOrEditor();
        transferService.cancelTransfer(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<TransferResult>> transferConversation(
            @RequestBody TransferConversationRequest request) {
        requireOwnerOrEditor();
        Long conversationId = request.conversationId();
        Long fromAgentId = request.fromAgentId();
        Long toAgentId = request.toAgentId();
        String reason = request.reason();

        TransferResult result = transferService.transferConversation(conversationId, fromAgentId, toAgentId, reason);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
