package com.chatbot.core.message.store.controller;

import com.chatbot.core.message.store.dto.ConversationResponse;
import com.chatbot.core.message.store.dto.ConversationInboxFilterRequest;
import com.chatbot.core.message.store.dto.ChartDataPointResponse;
import com.chatbot.core.message.store.dto.ActivityResponse;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.service.ConversationResponseEnricher;
import com.chatbot.core.message.store.service.ConversationService;
import com.chatbot.core.message.store.service.ConversationStatisticsService;
import com.chatbot.core.message.store.service.SLAMonitorService;
import com.chatbot.core.kernel.tenant.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
// import io.swagger.v3.oas.annotations.responses.ApiResponse; // Use fully qualified name to avoid conflict
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import java.security.Principal;
import java.util.List;
import java.util.Map;

import com.chatbot.core.user.repository.AuthRepository;
import com.chatbot.core.user.model.User;
import com.chatbot.core.message.store.model.ConversationEvent;
import com.chatbot.core.message.store.service.ConversationEventService;

@RestController
@RequestMapping("/api/conversations")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Conversation Management", description = "Conversation and messaging operations")
public class ConversationController {

    private final ConversationService conversationService;
    private final ConversationStatisticsService conversationStatisticsService;
    private final ConversationResponseEnricher conversationResponseEnricher;
    private final AuthRepository authRepository;
    private final SLAMonitorService slaMonitorService;
    private final ConversationEventService conversationEventService;
    private final com.chatbot.core.message.store.mapper.ConversationEventMapper conversationEventMapper;

    // --------------------------------------------------------------------------
    // 1. LẤY TẤT CẢ CONVERSATIONS (Default)
    // --------------------------------------------------------------------------
    @GetMapping
    public Page<ConversationResponse> listAllConversations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Fetching all conversations, page: " + page + ", size: " + size);
        return conversationResponseEnricher.toResponsePage(
                conversationService.getConversations(page, size));
    }

    @GetMapping("/inbox")
    @Operation(summary = "Search tenant conversations with inbox filters")
    public Page<ConversationResponse> searchInbox(
            @ModelAttribute ConversationInboxFilterRequest filters,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return conversationResponseEnricher.toResponsePage(
                conversationService.searchInbox(filters, page, size));
    }

    // --------------------------------------------------------------------------
    // 1a. Bot Inbox: Conversations đang được bot xử lý
    // --------------------------------------------------------------------------
    @GetMapping("/bot-inbox")
    @Operation(
        summary = "Get bot inbox conversations",
        description = "Retrieve conversations currently being handled by bot (isTakenOverByAgent = false)",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Bot inbox conversations retrieved successfully",
                content = @Content(schema = @Schema(implementation = Page.class)))
        }
    )
    public Page<ConversationResponse> getBotInbox(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Fetching bot inbox conversations, page: " + page + ", size: " + size);
        return conversationResponseEnricher.toResponsePage(
                conversationService.getBotInboxConversations(page, size));
    }

    // --------------------------------------------------------------------------
    // 1b. Agent Inbox: Conversations đang được agent xử lý
    // --------------------------------------------------------------------------
    @GetMapping("/agent-inbox")
    @Operation(
        summary = "Get agent inbox conversations",
        description = "Retrieve conversations currently being handled by agents (isTakenOverByAgent = true)",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Agent inbox conversations retrieved successfully",
                content = @Content(schema = @Schema(implementation = Page.class)))
        }
    )
    public Page<ConversationResponse> getAgentInbox(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Fetching agent inbox conversations, page: " + page + ", size: " + size);
        return conversationResponseEnricher.toResponsePage(
                conversationService.getAgentInboxConversations(page, size));
    }

    // --------------------------------------------------------------------------
    // SLA Monitoring: Get SLA metrics for tenant
    // --------------------------------------------------------------------------
    @GetMapping("/sla-metrics")
    @Operation(
        summary = "Get SLA metrics",
        description = "Retrieve SLA compliance metrics for the current tenant",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "SLA metrics retrieved successfully")
        }
    )
    public Map<String, Object> getSLAMetrics() {
        log.info("Fetching SLA metrics");
        return slaMonitorService.getSLAMetrics(TenantContext.getTenantId());
    }

    // --------------------------------------------------------------------------
    // 2 LỌC THEO CONNECTION ID của Owner
    // --------------------------------------------------------------------------
    @GetMapping("/by-owner-connection")
    @Operation(
        summary = "Get conversations by owner and connection",
        description = "Retrieve conversations for a specific owner and connection",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversations retrieved successfully",
                content = @Content(schema = @Schema(implementation = Page.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized")
        }
    )
    public Page<ConversationResponse> getConversationsByOwnerAndConnection(
            @RequestParam UUID connectionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Principal principal
    ) {
        String ownerId = principal.getName();

        return conversationResponseEnricher.toResponsePage(
                conversationService.getConversationsByOwnerIdAndConnectionId(ownerId, connectionId, page, size));
    }

    // --------------------------------------------------------------------------
    // 3. LỌC THEO OWNER ID (Dành cho UI quản lý các Conversation của 1 người
    // dùng/công ty)
    // --------------------------------------------------------------------------
    @GetMapping("/by-owner")
    @Operation(
        summary = "Get conversations by owner",
        description = "Retrieve all conversations for a specific owner",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversations retrieved successfully",
                content = @Content(schema = @Schema(implementation = Page.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized")
        }
    )
    public Page<ConversationResponse> listByOwnerId(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,        
            Principal principal) {        
        String ownerId = principal.getName();        
        log.info("Fetching conversations by ownerId: " + ownerId);
        return conversationResponseEnricher.toResponsePage(
                conversationService.getConversationsByOwnerId(ownerId, page, size));
    }

    // --------------------------------------------------------------------------
    // CÁC ENDPOINT KHÁC
    // --------------------------------------------------------------------------

    // POST /api/conversations/{conversationId}/close
    // Endpoint để đóng cuộc trò chuyện
    @PostMapping("/{conversationId}/close")
    @Operation(
        summary = "Close conversation",
        description = "Close an active conversation",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversation closed successfully",
                content = @Content(schema = @Schema(implementation = ConversationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversation not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<ConversationResponse>> close(@PathVariable Long conversationId) {
        try {
            Conversation c = conversationService.closeConversation(conversationId);
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(conversationResponseEnricher.toResponse(c)));
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found or could not be closed", e);
        }
    }

    // POST /api/conversations/find-or-create (Hỗ trợ tạo mới/debug/webhook)
    @PostMapping("/find-or-create")
    @Operation(
        summary = "Find or create conversation",
        description = "Find existing conversation or create new one for user",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversation found or created successfully",
                content = @Content(schema = @Schema(implementation = ConversationResponse.class)))
        }
    )
    public ConversationResponse findOrCreate(
            @RequestParam UUID connectionId,
            @RequestParam String externalUserId,
            @RequestParam Channel channel) {
        Conversation c = conversationService.findOrCreate(connectionId, externalUserId, channel);
        return conversationResponseEnricher.toResponse(c);
    }

    // =========================================================================
    // ENDPOINT MỚI: XỬ LÝ HANDOVER/TAKEOVER
    // =========================================================================

    /**
     * Endpoint để Agent tiếp quản (Takeover) Conversation.
     * Botpress sẽ bị ngắt.
     * POST /api/conversations/{conversationId}/takeover?agentId={agentId}
     * 
     * @param conversationId ID của Conversation
     * @param agentId        ID của Agent đang thực hiện tiếp quản
     * @return ConversationResponse đã được cập nhật
     */
    @PostMapping("/{conversationId}/takeover")
    @Operation(
        summary = "Takeover conversation",
        description = "Agent takes over control of conversation from bot",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversation taken over successfully",
                content = @Content(schema = @Schema(implementation = ConversationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Cannot takeover conversation"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversation not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<ConversationResponse>> takeover(
            @PathVariable Long conversationId,
            @RequestParam Long agentId // Agent ID được truyền từ Agent UI
    ) {
        try {
            Conversation c = conversationService.takeoverConversation(conversationId, agentId);
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(conversationResponseEnricher.toResponse(c)));
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found for takeover", e);
        }
    }

    /**
     * Endpoint để Agent giải phóng (Release) Conversation.
     * Botpress sẽ được kích hoạt lại.
     * POST /api/conversations/{conversationId}/release
     * 
     * @param conversationId ID của Conversation
     * @return ConversationResponse đã được cập nhật
     */
    @PostMapping("/{conversationId}/release")
    @Operation(
        summary = "Release conversation",
        description = "Agent releases conversation back to bot",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversation released successfully",
                content = @Content(schema = @Schema(implementation = ConversationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Cannot release conversation"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversation not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<ConversationResponse>> release(@PathVariable Long conversationId) {
        try {
            Conversation c = conversationService.releaseConversation(conversationId);
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(conversationResponseEnricher.toResponse(c)));
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found for release", e);
        }
    }

    // =========================================================================
    // ENDPOINT MỚI: CẬP NHẬT TRẠNG THÁI TAKEN OVER
    // =========================================================================

    /**
     * Cập nhật trạng thái isTakenOverByAgent của một conversation
     * PATCH /api/conversations/{conversationId}/taken-over
     * 
     * @param conversationId ID của conversation cần cập nhật
     * @param isTakenOver Giá trị mới cho trạng thái take over (true/false)
     * @param principal Thông tin người dùng hiện tại
     * @return ConversationResponse đã được cập nhật
     */
    @PatchMapping("/{conversationId}/taken-over")
    @Operation(
        summary = "Update taken over status",
        description = "Update the taken over status of a conversation",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Status updated successfully",
                content = @Content(schema = @Schema(implementation = ConversationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Permission denied"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversation not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<ConversationResponse>> updateTakenOverStatus(
            @PathVariable Long conversationId,
            @RequestParam Boolean isTakenOver,
            Principal principal) {
        try {
            String ownerId = principal.getName();
            Long agentId = null;
            if (isTakenOver) {
                agentId = authRepository.findByEmail(ownerId)
                    .map(User::getId)
                    .orElse(null);
            }
            Conversation updatedConversation = conversationService.updateTakenOverStatus(conversationId, isTakenOver, agentId, ownerId);
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(conversationResponseEnricher.toResponse(updatedConversation)));
        } catch (RuntimeException e) {
            if (e.getMessage().contains("permission")) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage(), e);
            }
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        }
    }
    
    // =========================================================================
    // END ENDPOINT MỚI
    // =========================================================================

    /**
     * Xóa vĩnh viễn một conversation khỏi hệ thống
     * DELETE /api/conversations/{conversationId}
     * @param conversationId ID của conversation cần xóa
     * @param principal Thông tin người dùng hiện tại
     * @return 204 No Content nếu xóa thành công
     */
    @DeleteMapping("/{conversationId}")
    @Operation(
        summary = "Delete conversation",
        description = "Permanently delete a conversation",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Conversation deleted successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Permission denied"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversation not found")
        }
    )
    public ResponseEntity<Void> deleteConversation(
        @PathVariable Long conversationId,
        Principal principal) {
        
        try {
            String ownerId = principal.getName(); // Lấy username từ Principal
            conversationService.deleteConversation(conversationId, ownerId);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage(), e);
        }
    }

    // --------------------------------------------------------------------------
    // ENDPOINT MỚI: GET CONVERSATION BY ID
    // --------------------------------------------------------------------------
    @GetMapping("/{conversationId}/events")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<List<com.chatbot.core.message.store.dto.ConversationEventResponse>>> getConversationEvents(@PathVariable Long conversationId) {
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(conversationEventService.getEvents(conversationId).stream()
                .map(conversationEventMapper::toResponse).toList()));
    }

    @GetMapping("/{conversationId}")
    @Operation(
        summary = "Get conversation by ID",
        description = "Retrieve a specific conversation by its ID",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversation retrieved successfully",
                content = @Content(schema = @Schema(implementation = ConversationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversation not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<ConversationResponse>> getConversationById(@PathVariable Long conversationId) {
        try {
            Conversation conversation = conversationService.getConversationById(conversationId);
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(conversationResponseEnricher.toResponse(conversation)));
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found", e);
        }
    }

    // --------------------------------------------------------------------------
    // ENDPOINT MỚI: UPDATE CONVERSATION
    // --------------------------------------------------------------------------
    @PutMapping("/{conversationId}")
    @Operation(
        summary = "Update conversation",
        description = "Update conversation details",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversation updated successfully",
                content = @Content(schema = @Schema(implementation = ConversationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Conversation not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<ConversationResponse>> updateConversation(
            @PathVariable Long conversationId,
            @RequestBody ConversationResponse conversationDto,
            Principal principal) {
        try {
            String ownerId = principal.getName();
            Conversation updatedConversation = conversationService.updateConversation(conversationId, conversationDto, ownerId);
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(conversationResponseEnricher.toResponse(updatedConversation)));
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found or cannot be updated", e);
        }
    }

    // --------------------------------------------------------------------------
    // ENDPOINT MỚI: SEARCH CONVERSATIONS
    // --------------------------------------------------------------------------
    @GetMapping("/search")
    @Operation(
        summary = "Search conversations",
        description = "Search conversations by various criteria",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Conversations found",
                content = @Content(schema = @Schema(implementation = Page.class)))
        }
    )
    public Page<ConversationResponse> searchConversations(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String dateRange,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Principal principal) {
        String ownerId = principal.getName();
        return conversationResponseEnricher.toResponsePage(
                conversationService.searchConversations(ownerId, query, channel, dateRange, page, size));
    }

    // --------------------------------------------------------------------------
    // ENDPOINT MỚI: GET CONVERSATION STATISTICS
    // --------------------------------------------------------------------------
    @GetMapping("/statistics")
    @Operation(
        summary = "Get conversation statistics",
        description = "Retrieve statistics about conversations",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Statistics retrieved successfully")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<com.chatbot.core.message.store.dto.ConversationStatisticsResponse>> getConversationStatistics(Principal principal) {
        try {
            String ownerId = principal.getName();
            var statistics = conversationStatisticsService.getConversationStatistics(ownerId);
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(statistics));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve statistics", e);
        }
    }

    // --------------------------------------------------------------------------
    // ENDPOINT MỚI: GET CONVERSATION CHART DATA
    // --------------------------------------------------------------------------
    @GetMapping("/chart")
    @Operation(
        summary = "Get conversation chart data",
        description = "Retrieve chart data for conversations based on time period",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Chart data retrieved successfully")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<List<ChartDataPointResponse>>> getConversationChart(
            @Parameter(description = "Time period for chart data (7d, 1m, 3m, 1y)")
            @RequestParam(defaultValue = "7d") String period,
            Principal principal) {
        try {
            String ownerId = principal.getName();
            List<ChartDataPointResponse> chartData = conversationStatisticsService.getConversationChartData(ownerId, period);
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(chartData));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve chart data", e);
        }
    }

    // --------------------------------------------------------------------------
    // ENDPOINT MỚI: GET RECENT ACTIVITY
    // --------------------------------------------------------------------------
    @GetMapping("/activity")
    @Operation(
        summary = "Get recent activities for dashboard",
        description = "Retrieve list of recent activities for current tenant based on recent conversations",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Activities retrieved successfully")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<List<ActivityResponse>>> getRecentActivity(
            @RequestParam(defaultValue = "10") int limit,
            Principal principal) {
        try {
            String ownerId = principal.getName();
            Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
            org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, limit);
            List<ActivityResponse> activities = conversationStatisticsService.getRecentActivity(ownerId, tenantId, pageable);
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(activities));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve recent activity", e);
        }
    }

   // --------------------------------------------------------------------------
   // ENDPOINT MỚI: XÓA NHIỀU CONVERSATIONS
   // --------------------------------------------------------------------------

  /**
     *      * Xóa vĩnh viễn nhiều conversations khỏi hệ thống.
     *      * DELETE /api/conversations/batch-delete
     *      * @param conversationIds Danh sách ID của conversations cần xóa (trong
     * Request Body)
     *      * @param principal Thông tin người dùng hiện tại
     *      * @return 204 No Content nếu xóa thành công
     *      
     */    

    @DeleteMapping("/batch-delete")
    @Operation(
        summary = "Batch delete conversations",
        description = "Delete multiple conversations at once",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Conversations deleted successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid conversation IDs list"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Permission denied")
        }
    )
    public ResponseEntity<Void> deleteConversations(
            @RequestBody List<Long> conversationIds,
            Principal principal) {
        
        if (conversationIds == null || conversationIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Conversation IDs list cannot be empty");
        }
        
        try {
            String ownerId = principal.getName();
            // Giả định ConversationService có method mới: deleteConversationsByIds
            conversationService.deleteConversations(conversationIds, ownerId);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to delete some conversations", e);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Error bulk deleting conversations", e);
        }
    }
}