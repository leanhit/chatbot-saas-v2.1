package com.chatbot.core.penny.escalation;

import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ErrorCode;
import com.chatbot.core.kernel.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.core.penny.escalation.dto.EscalationTicketRequest;
import com.chatbot.core.penny.escalation.dto.EscalationTicketResponse;
import com.chatbot.core.penny.escalation.dto.AssignEscalationTicketRequest;
import com.chatbot.core.penny.escalation.dto.ResolveEscalationTicketRequest;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

/**
 * EscalationTicketController — Admin REST API for managing escalation tickets
 *
 * Provides CRUD operations for escalation tickets used in human handoff.
 * Reads require active tenant membership; writes require the tenant owner or editor.
 */
@RestController
@RequestMapping("/api/penny/bots/{botId}/escalation")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("isAuthenticated()")
public class EscalationTicketController {

    private final EscalationTicketRepository escalationTicketRepository;
    private final com.chatbot.core.penny.escalation.mapper.EscalationTicketMapper escalationTicketMapper;
    private final PennyBotRepository pennyBotRepository;
    private final TenantPermissionValidator permissionValidator;

    private Long requireActiveMember(UUID botId) {
        Long tenantId = SecurityUtils.getCurrentTenantId()
            .orElseThrow(() -> new IllegalStateException("Tenant ID not found in security context"));
        String email = permissionValidator.getCurrentUserEmail();
        if (email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access escalation tickets");
        }
        pennyBotRepository.findByIdAndTenantId(botId, tenantId)
            .orElseThrow(() -> new IllegalArgumentException("Bot not found for tenant"));
        return tenantId;
    }

    private Long requireOwnerOrEditor(UUID botId) {
        Long tenantId = SecurityUtils.getCurrentTenantId()
            .orElseThrow(() -> new IllegalStateException("Tenant ID not found in security context"));
        String email = permissionValidator.getCurrentUserEmail();
        if (email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can modify or delete escalation tickets");
        }
        pennyBotRepository.findByIdAndTenantId(botId, tenantId)
            .orElseThrow(() -> new IllegalArgumentException("Bot not found for tenant"));
        return tenantId;
    }

    /**
     * Get all escalation tickets for a bot (paginated)
     * GET /api/penny/bots/{botId}/escalation/tickets?page=0&size=20
     */
    @GetMapping("/tickets")
    public ResponseEntity<ApiResponse<Page<EscalationTicketResponse>>> getTickets(
            @PathVariable UUID botId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        
        log.debug("📋 Fetching escalation tickets for bot: {} (page: {}, size: {})", botId, page, size);
        
        Sort sort = sortDir.equalsIgnoreCase("asc")
            ? Sort.by(sortBy).ascending()
            : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        Long tenantId = requireActiveMember(botId);
        
        Page<EscalationTicket> tickets = escalationTicketRepository
            .findByBotIdAndTenantId(botId, tenantId, pageable);
        
        return ResponseEntity.ok(ApiResponse.success(tickets.map(escalationTicketMapper::toResponse)));
    }

    /**
     * Get tickets by status for a bot
     * GET /api/penny/bots/{botId}/escalation/tickets/status/{status}
     */
    @GetMapping("/tickets/status/{status}")
    public ResponseEntity<ApiResponse<List<EscalationTicketResponse>>> getTicketsByStatus(
            @PathVariable UUID botId,
            @PathVariable String status) {
        
        log.debug("📋 Fetching escalation tickets for bot: {} with status: {}", botId, status);

        Long tenantId = requireActiveMember(botId);
        List<EscalationTicket> tickets = escalationTicketRepository
            .findByBotIdAndTenantIdAndStatus(botId, tenantId, status);
        
        return ResponseEntity.ok(ApiResponse.success(tickets.stream().map(escalationTicketMapper::toResponse).toList()));
    }

    /**
     * Get a specific escalation ticket by ID
     * GET /api/penny/bots/{botId}/escalation/tickets/{id}
     */
    @GetMapping("/tickets/{id}")
    public ResponseEntity<ApiResponse<EscalationTicketResponse>> getTicket(
            @PathVariable UUID botId,
            @PathVariable UUID id) {
        
        log.debug("📖 Fetching escalation ticket: {} for bot: {}", id, botId);
        
        Long tenantId = requireActiveMember(botId);
        return escalationTicketRepository.findByIdAndBotIdAndTenantId(id, botId, tenantId)
            .map(ticket -> ResponseEntity.ok(ApiResponse.success(escalationTicketMapper.toResponse(ticket))))
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Create a new escalation ticket
     * POST /api/penny/bots/{botId}/escalation/tickets
     */
    @PostMapping("/tickets")
    public ResponseEntity<ApiResponse<EscalationTicketResponse>> createTicket(
            @PathVariable UUID botId,
            @Valid @RequestBody EscalationTicketRequest request) {
        
        log.info("📝 Creating escalation ticket for bot: {}", botId);
        
        Long tenantId = requireActiveMember(botId);
        EscalationTicket ticket = new EscalationTicket();
        ticket.setBotId(botId);
        ticket.setTenantId(tenantId);
        ticket.setId(UUID.randomUUID());
        ticket.setUserId(request.userId());
        ticket.setConversationId(request.conversationId());
        ticket.setReason(request.reason());
        ticket.setStatus(request.status());
        ticket.setPriority(request.priority());
        ticket.setAssignedAgentId(request.assignedAgentId());
        ticket.setConfidenceScore(request.confidenceScore());
        ticket.setMetadata(request.metadata());
        
        // Set default status if not provided
        if (ticket.getStatus() == null || ticket.getStatus().isBlank()) {
            ticket.setStatus("PENDING");
        }
        
        // Set default priority if not provided
        if (ticket.getPriority() == null || ticket.getPriority().isBlank()) {
            ticket.setPriority("NORMAL");
        }
        
        EscalationTicket saved = escalationTicketRepository.save(ticket);
        log.info("✅ Created escalation ticket: {}", saved.getId());
        
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(escalationTicketMapper.toResponse(saved)));
    }

    /**
     * Update an escalation ticket
     * PUT /api/penny/bots/{botId}/escalation/tickets/{id}
     */
    @PutMapping("/tickets/{id}")
    public ResponseEntity<ApiResponse<EscalationTicketResponse>> updateTicket(
            @PathVariable UUID botId,
            @PathVariable UUID id,
            @Valid @RequestBody EscalationTicketRequest request) {
        
        log.info("✏️ Updating escalation ticket: {} for bot: {}", id, botId);
        
        Long tenantId = requireOwnerOrEditor(botId);
        return escalationTicketRepository.findByIdAndBotIdAndTenantId(id, botId, tenantId)
            .map(existingTicket -> {
                // Update fields
                existingTicket.setReason(request.reason());
                existingTicket.setStatus(request.status());
                existingTicket.setPriority(request.priority());
                existingTicket.setAssignedAgentId(request.assignedAgentId());
                existingTicket.setMetadata(request.metadata());
                
                // If resolving, set resolvedAt and resolutionNotes
                if ("RESOLVED".equals(request.status()) && existingTicket.getResolvedAt() == null) {
                    existingTicket.setResolvedAt(com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime());
                    existingTicket.setResolutionNotes(request.resolutionNotes());
                }
                
                EscalationTicket saved = escalationTicketRepository.save(existingTicket);
                log.info("✅ Updated escalation ticket: {}", saved.getId());
                return ResponseEntity.ok(ApiResponse.success(escalationTicketMapper.toResponse(saved)));
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Delete an escalation ticket
     * DELETE /api/penny/bots/{botId}/escalation/tickets/{id}
     */
    @DeleteMapping("/tickets/{id}")
    public ResponseEntity<Void> deleteTicket(
            @PathVariable UUID botId,
            @PathVariable UUID id) {
        
        log.info("🗑️ Deleting escalation ticket: {} for bot: {}", id, botId);
        
        Long tenantId = requireOwnerOrEditor(botId);
        return escalationTicketRepository.findByIdAndBotIdAndTenantId(id, botId, tenantId)
            .map(ticket -> {
                escalationTicketRepository.deleteById(id);
                log.info("✅ Deleted escalation ticket: {}", id);
                return ResponseEntity.noContent().<Void>build();
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Assign ticket to an agent
     * POST /api/penny/bots/{botId}/escalation/tickets/{id}/assign
     */
    @PostMapping("/tickets/{id}/assign")
    public ResponseEntity<ApiResponse<EscalationTicketResponse>> assignTicket(
            @PathVariable UUID botId,
            @PathVariable UUID id,
            @RequestBody AssignEscalationTicketRequest request) {
        
        Long tenantId = requireActiveMember(botId);
        String agentId = request.agentId();
        if (agentId == null || agentId.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        
        log.info("👤 Assigning ticket {} to agent: {}", id, agentId);
        
        return escalationTicketRepository.findByIdAndBotIdAndTenantId(id, botId, tenantId)
            .map(ticket -> {
                ticket.markAsAssigned(agentId);
                EscalationTicket saved = escalationTicketRepository.save(ticket);
                log.info("✅ Assigned ticket {} to agent: {}", id, agentId);
                return ResponseEntity.ok(ApiResponse.success(escalationTicketMapper.toResponse(saved)));
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Resolve a ticket
     * POST /api/penny/bots/{botId}/escalation/tickets/{id}/resolve
     */
    @PostMapping("/tickets/{id}/resolve")
    public ResponseEntity<ApiResponse<EscalationTicketResponse>> resolveTicket(
            @PathVariable UUID botId,
            @PathVariable UUID id,
            @RequestBody ResolveEscalationTicketRequest request) {
        
        Long tenantId = requireActiveMember(botId);
        String notes = request.notes();
        
        log.info("✅ Resolving ticket: {} for bot: {}", id, botId);
        
        return escalationTicketRepository.findByIdAndBotIdAndTenantId(id, botId, tenantId)
            .map(ticket -> {
                ticket.markAsResolved(notes);
                EscalationTicket saved = escalationTicketRepository.save(ticket);
                log.info("✅ Resolved ticket: {}", id);
                return ResponseEntity.ok(ApiResponse.success(escalationTicketMapper.toResponse(saved)));
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Cancel a ticket
     * POST /api/penny/bots/{botId}/escalation/tickets/{id}/cancel
     */
    @PostMapping("/tickets/{id}/cancel")
    public ResponseEntity<ApiResponse<EscalationTicketResponse>> cancelTicket(
            @PathVariable UUID botId,
            @PathVariable UUID id) {
        
        Long tenantId = requireActiveMember(botId);
        log.info("❌ Cancelling ticket: {} for bot: {}", id, botId);
        
        return escalationTicketRepository.findByIdAndBotIdAndTenantId(id, botId, tenantId)
            .map(ticket -> {
                ticket.cancel();
                EscalationTicket saved = escalationTicketRepository.save(ticket);
                log.info("✅ Cancelled ticket: {}", id);
                return ResponseEntity.ok(ApiResponse.success(escalationTicketMapper.toResponse(saved)));
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Get pending tickets for a bot
     * GET /api/penny/bots/{botId}/escalation/tickets/pending
     */
    @GetMapping("/tickets/pending")
    public ResponseEntity<ApiResponse<List<EscalationTicketResponse>>> getPendingTickets(
            @PathVariable UUID botId) {
        
        log.debug("📋 Fetching pending tickets for bot: {}", botId);

        Long tenantId = requireActiveMember(botId);
        List<EscalationTicket> tickets = escalationTicketRepository
            .findPendingTickets(botId, tenantId);
        
        return ResponseEntity.ok(ApiResponse.success(tickets.stream().map(escalationTicketMapper::toResponse).toList()));
    }

    /**
     * Get statistics for escalation tickets
     * GET /api/penny/bots/{botId}/escalation/stats
     */
    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStats(
            @PathVariable UUID botId) {
        
        log.debug("📊 Fetching escalation stats for bot: {}", botId);

        Long tenantId = requireActiveMember(botId);
        
        long totalTickets = escalationTicketRepository.countByBotIdAndTenantId(botId, tenantId);
        long pendingTickets = escalationTicketRepository.countByBotIdAndTenantIdAndStatus(botId, tenantId, "PENDING");
        long assignedTickets = escalationTicketRepository.countByBotIdAndTenantIdAndStatus(botId, tenantId, "ASSIGNED");
        long resolvedTickets = escalationTicketRepository.countByBotIdAndTenantIdAndStatus(botId, tenantId, "RESOLVED");
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalTickets", totalTickets);
        stats.put("pendingTickets", pendingTickets);
        stats.put("assignedTickets", assignedTickets);
        stats.put("resolvedTickets", resolvedTickets);
        stats.put("cancelledTickets", totalTickets - pendingTickets - assignedTickets - resolvedTickets);
        
        return ResponseEntity.ok(ApiResponse.success(stats));
    }
}
