package com.chatbot.core.routing.service;

import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.model.AgentWorkload;
import com.chatbot.core.routing.model.ConversationTransfer;
import com.chatbot.core.routing.repository.AgentWorkloadRepository;
import com.chatbot.core.routing.repository.ConversationTransferRepository;
import com.chatbot.core.message.store.service.ConversationEventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransferService {

    private final ConversationTransferRepository transferRepository;
    private final ConversationRepository conversationRepository;
    private final AgentWorkloadRepository agentWorkloadRepository;
    private final ConversationEventService conversationEventService;

    @Transactional("appTransactionManager")
    public ConversationTransferResponse createTransfer(CreateTransferRequest request) {
        log.info("Creating transfer for conversation {} from agent {} to agent {}",
                request.conversationId(), request.fromAgentId(), request.toAgentId());

        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();

        // Validate conversation exists (tenant-scoped)
        Conversation conversation = conversationRepository.findByIdAndTenantId(request.conversationId(), tenantId)
                .orElseThrow(() -> new RuntimeException("Conversation not found"));

        // Validate agents exist and are available
        AgentWorkload fromAgent = agentWorkloadRepository.findByTenantIdAndAgentId(tenantId, request.fromAgentId())
                .orElseThrow(() -> new RuntimeException("From agent not found"));

        AgentWorkload toAgent = agentWorkloadRepository.findByTenantIdAndAgentId(tenantId, request.toAgentId())
                .orElseThrow(() -> new RuntimeException("To agent not found"));

        if (!toAgent. isAvailable()) {
            throw new IllegalStateException("Target agent is not available for transfer");
        }

        // Check if there's already a pending transfer for this conversation
        transferRepository.findByTenantIdAndConversationIdAndStatus(
                tenantId, request.conversationId(), ConversationTransfer.TransferStatus.PENDING.name())
                .ifPresent(existing -> {
                    throw new IllegalStateException("Pending transfer already exists for this conversation");
                });

        ConversationTransfer transfer = ConversationTransfer.builder()
                .tenantId(tenantId)
                .conversationId(request.conversationId())
                .fromAgentId(request.fromAgentId())
                .toAgentId(request.toAgentId())
                .transferReason(request.transferReason())
                .transferType(request.transferType().name())
                .status(ConversationTransfer.TransferStatus.PENDING.name())
                .notes(request.notes())
                .transferredBy(request.transferredBy())
                .build();

        ConversationTransfer saved = transferRepository.save(transfer);
        log.info("Transfer created successfully with ID: {}", saved.getId());
        conversationEventService.record(saved.getConversationId(), ConversationEventService.TRANSFER_CREATED,
                ConversationEventService.ACTOR_SYSTEM, null,
                String.valueOf(request.fromAgentId()), String.valueOf(request.toAgentId()), null);

        return mapToDto(saved);
    }

    private ConversationTransfer findTransferForTenant(Long transferId) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Tenant context not set");
        }
        return transferRepository.findByIdAndTenantIdWithLock(transferId, tenantId)
                .orElseThrow(() -> new RuntimeException("Transfer not found"));
    }

    @Transactional("appTransactionManager")
    public ConversationTransferResponse acceptTransfer(Long transferId) {
        log.info("Accepting transfer with ID: {}", transferId);

        ConversationTransfer transfer = findTransferForTenant(transferId);

        if (!ConversationTransfer.TransferStatus.PENDING.name().equals(transfer.getStatus())) {
            throw new IllegalStateException("Transfer is not in pending status");
        }

        transfer.setStatus(ConversationTransfer.TransferStatus.ACCEPTED.name());
        transfer.setAcceptedAt(DateUtils.nowUtcLocalDateTime());

        // Update conversation assignment (tenant-scoped)
        Conversation conversation = conversationRepository.findByIdAndTenantId(transfer.getConversationId(), transfer.getTenantId())
                .orElseThrow(() -> new RuntimeException("Conversation not found"));
        conversation.setAgentAssignedId(transfer.getToAgentId());
        conversationRepository.save(conversation);

        // Update agent workloads
        updateAgentWorkload(transfer.getFromAgentId(), -1);
        updateAgentWorkload(transfer.getToAgentId(), 1);

        ConversationTransfer updated = transferRepository.save(transfer);
        log.info("Transfer accepted successfully");
        conversationEventService.record(transfer.getConversationId(), ConversationEventService.TRANSFER_ACCEPTED,
                ConversationEventService.ACTOR_AGENT, String.valueOf(transfer.getToAgentId()), null, null, null);

        return mapToDto(updated);
    }

    @Transactional("appTransactionManager")
    public ConversationTransferResponse rejectTransfer(Long transferId, String reason) {
        log.info("Rejecting transfer with ID: {}", transferId);

        ConversationTransfer transfer = findTransferForTenant(transferId);

        if (!ConversationTransfer.TransferStatus.PENDING.name().equals(transfer.getStatus())) {
            throw new IllegalStateException("Transfer is not in pending status");
        }

        transfer.setStatus(ConversationTransfer.TransferStatus.REJECTED.name());
        transfer.setRejectedAt(DateUtils.nowUtcLocalDateTime());
        if (reason != null) {
            transfer.setNotes(reason);
        }

        ConversationTransfer updated = transferRepository.save(transfer);
        log.info("Transfer rejected successfully");
        conversationEventService.record(transfer.getConversationId(), ConversationEventService.TRANSFER_REJECTED,
                ConversationEventService.ACTOR_AGENT, String.valueOf(transfer.getToAgentId()), null, null, reason);

        return mapToDto(updated);
    }

    @Transactional("appTransactionManager")
    public ConversationTransferResponse completeTransfer(Long transferId) {
        log.info("Completing transfer with ID: {}", transferId);

        ConversationTransfer transfer = findTransferForTenant(transferId);

        if (!ConversationTransfer.TransferStatus.ACCEPTED.name().equals(transfer.getStatus())) {
            throw new IllegalStateException("Transfer must be accepted before completion");
        }

        transfer.setStatus(ConversationTransfer.TransferStatus.COMPLETED.name());
        transfer.setCompletedAt(DateUtils.nowUtcLocalDateTime());

        ConversationTransfer updated = transferRepository.save(transfer);
        log.info("Transfer completed successfully");
        conversationEventService.record(transfer.getConversationId(), ConversationEventService.TRANSFER_COMPLETED,
                ConversationEventService.ACTOR_SYSTEM, null, null, null, null);

        return mapToDto(updated);
    }

    @Transactional("appTransactionManager")
    public void cancelTransfer(Long transferId) {
        log.info("Cancelling transfer with ID: {}", transferId);

        ConversationTransfer transfer = findTransferForTenant(transferId);

        if (ConversationTransfer.TransferStatus.COMPLETED.name().equals(transfer.getStatus())) {
            throw new IllegalStateException("Cannot cancel a completed transfer");
        }

        transfer.setStatus(ConversationTransfer.TransferStatus.CANCELLED.name());
        transferRepository.save(transfer);
        log.info("Transfer cancelled successfully");
        conversationEventService.record(transfer.getConversationId(), ConversationEventService.TRANSFER_CANCELLED,
                ConversationEventService.ACTOR_SYSTEM, null, null, null, null);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public ConversationTransferResponse getTransferById(Long transferId) {
        ConversationTransfer transfer = findTransferForTenant(transferId);
        return mapToDto(transfer);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<ConversationTransferResponse> getTransfersByConversation(Long conversationId) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<ConversationTransfer> transfers = transferRepository
                .findByTenantIdAndConversationIdOrderByCreatedAtDesc(tenantId, conversationId);
        return transfers.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<ConversationTransferResponse> getTransfersByAgent(Long agentId) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<ConversationTransfer> transfers = transferRepository
                .findByTenantIdAndFromAgentIdOrderByCreatedAtDesc(tenantId, agentId);
        transfers.addAll(transferRepository.findByTenantIdAndToAgentIdOrderByCreatedAtDesc(tenantId, agentId));
        return transfers.stream()
                .sorted((t1, t2) -> t2.getCreatedAt().compareTo(t1.getCreatedAt()))
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<ConversationTransferResponse> getPendingTransfers() {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<ConversationTransfer> transfers = transferRepository
                .findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, ConversationTransfer.TransferStatus.PENDING.name());
        return transfers.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    private static final int MAX_LIST_SIZE = 200;

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<ConversationTransferResponse> getAllTransfers() {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<ConversationTransfer> transfers = transferRepository.findByTenantId(tenantId, PageRequest.of(0, MAX_LIST_SIZE));
        return transfers.stream()
                .sorted((t1, t2) -> t2.getCreatedAt().compareTo(t1.getCreatedAt()))
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional("appTransactionManager")
    public TransferResult transferConversation(Long conversationId, Long fromAgentId, Long toAgentId, String reason) {
        log.info("Transferring conversation {} from agent {} to agent {}", conversationId, fromAgentId, toAgentId);

        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();

        try {
            // Validate conversation (tenant-scoped)
            Conversation conversation = conversationRepository.findByIdAndTenantId(conversationId, tenantId)
                    .orElseThrow(() -> new RuntimeException("Conversation not found"));

            // Validate target agent is available
            AgentWorkload toAgent = agentWorkloadRepository.findByTenantIdAndAgentId(tenantId, toAgentId)
                    .orElseThrow(() -> new RuntimeException("Target agent not found"));

            if (!toAgent. isAvailable()) {
                return TransferResult.builder()
                        .conversationId(conversationId)
                        .transferred(false)
                        .fromAgentId(fromAgentId)
                        .toAgentId(toAgentId)
                        .reason("Target agent is not available")
                        .build();
            }

            // Create transfer record
            CreateTransferRequest request = CreateTransferRequest.builder()
                    .conversationId(conversationId)
                    .fromAgentId(fromAgentId)
                    .toAgentId(toAgentId)
                    .transferReason(reason)
                    .transferType(ConversationTransfer.TransferType.MANUAL)
                    .build();

            ConversationTransferResponse transferDto = createTransfer(request);

            // Auto-accept the transfer for immediate transfer
            acceptTransfer(transferDto.id());

            return TransferResult.builder()
                    .conversationId(conversationId)
                    .transferred(true)
                    .fromAgentId(fromAgentId)
                    .toAgentId(toAgentId)
                    .transferId(transferDto.id())
                    .transferType(transferDto.transferType().name())
                    .status("COMPLETED")
                    .reason("Transfer completed successfully")
                    .build();

        } catch (Exception e) {
            log.error("Failed to transfer conversation {}", conversationId, e);
            return TransferResult.builder()
                    .conversationId(conversationId)
                    .transferred(false)
                    .fromAgentId(fromAgentId)
                    .toAgentId(toAgentId)
                    .reason("Transfer failed: " + e.getMessage())
                    .build();
        }
    }

    private void updateAgentWorkload(Long agentId, int delta) {
        try {
            Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
            AgentWorkload workload = agentWorkloadRepository.findByTenantIdAndAgentIdWithLock(tenantId, agentId)
                    .orElse(null);
            if (workload != null) {
                workload.setActiveConversations(Math.max(0, workload.getActiveConversations() + delta));
                agentWorkloadRepository.save(workload);
                log.info("Updated workload for agent {}: {} active conversations", agentId, workload.getActiveConversations());
            }
        } catch (Exception e) {
            log.error("Failed to update workload for agent {}", agentId, e);
        }
    }

    private ConversationTransferResponse mapToDto(ConversationTransfer transfer) {
        return ConversationTransferResponse.builder()
                .id(transfer.getId())
                .tenantId(transfer.getTenantId())
                .conversationId(transfer.getConversationId())
                .fromAgentId(transfer.getFromAgentId())
                .toAgentId(transfer.getToAgentId())
                .transferReason(transfer.getTransferReason())
                .transferType(ConversationTransfer.TransferType.valueOf(transfer.getTransferType()))
                .status(ConversationTransfer.TransferStatus.valueOf(transfer.getStatus()))
                .notes(transfer.getNotes())
                .transferredBy(transfer.getTransferredBy())
                .acceptedAt(transfer.getAcceptedAt())
                .rejectedAt(transfer.getRejectedAt())
                .completedAt(transfer.getCompletedAt())
                .createdAt(transfer.getCreatedAt())
                .build();
    }
}
