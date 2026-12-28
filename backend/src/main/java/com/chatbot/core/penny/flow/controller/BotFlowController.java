package com.chatbot.core.penny.flow.controller;

import com.chatbot.core.penny.flow.model.BotFlow;
import com.chatbot.core.penny.flow.model.BotFlowVersion;
import com.chatbot.core.penny.flow.service.BotFlowService;
import com.chatbot.core.penny.flow.service.FlowSandboxService;
import com.chatbot.core.penny.flow.service.FlowValidationService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * BotFlowController — REST API cho chatbot flow builder (Epic 3.3).
 * Tenant-scoped; write ops yêu cầu OWNER/EDITOR.
 */
@RestController
@RequestMapping("/api/penny/bots/{botId}/flows")
@RequiredArgsConstructor
@Slf4j
public class BotFlowController {

    private final BotFlowService flowService;
    private final TenantPermissionValidator tenantPermissionValidator;

    private Long getTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found");
        }
        return tenantId;
    }

    private void requireActiveMember() {
        Long tenantId = getTenantId();
        String email = tenantPermissionValidator.getCurrentUserEmail();
        if (email == null || !tenantPermissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException("Only active tenant members can access flows");
        }
    }

    private void requireEditor(Principal principal) {
        Long tenantId = getTenantId();
        String email = principal != null ? principal.getName() : tenantPermissionValidator.getCurrentUserEmail();
        if (!tenantPermissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException("Only OWNER or EDITOR can modify flows");
        }
    }

    // ---------- CRUD ----------

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BotFlow>> createFlow(
            @PathVariable UUID botId,
            @Valid @RequestBody CreateFlowRequest request,
            Principal principal) {
        requireEditor(principal);
        try {
            BotFlow flow = flowService.createFlow(botId, request.name(), request.graphJson(), principal.getName());
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(flow));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<BotFlow>>> listFlows(@PathVariable UUID botId) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(flowService.listFlows(botId)));
    }

    @GetMapping("/{flowId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BotFlow>> getFlow(@PathVariable UUID botId, @PathVariable UUID flowId) {
        requireActiveMember();
        return flowService.getFlow(flowId, botId)
                .map(f -> ResponseEntity.ok(ApiResponse.success(f)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{flowId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BotFlow>> updateDraft(
            @PathVariable UUID botId, @PathVariable UUID flowId,
            @Valid @RequestBody UpdateFlowRequest request,
            Principal principal) {
        requireEditor(principal);
        try {
            return flowService.updateDraft(flowId, botId, request.name(), request.graphJson(), principal.getName())
                    .map(f -> ResponseEntity.ok(ApiResponse.success(f)))
                    .orElse(ResponseEntity.notFound().build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @DeleteMapping("/{flowId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteFlow(
            @PathVariable UUID botId, @PathVariable UUID flowId, Principal principal) {
        requireEditor(principal);
        boolean deleted = flowService.deleteFlow(flowId, botId, principal.getName());
        return deleted
                ? ResponseEntity.ok(ApiResponse.success(null, "Flow deleted"))
                : ResponseEntity.notFound().build();
    }

    // ---------- Validate / Dry-run / Publish / Rollback ----------

    @PostMapping("/{flowId}/validate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<FlowValidationService.ValidationResult>> validate(
            @PathVariable UUID botId, @PathVariable UUID flowId) {
        requireActiveMember();
        try {
            return ResponseEntity.ok(ApiResponse.success(flowService.validate(flowId, botId)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/{flowId}/dry-run")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<FlowSandboxService.DryRunResult>> dryRun(
            @PathVariable UUID botId, @PathVariable UUID flowId,
            @Valid @RequestBody DryRunRequest request) {
        requireActiveMember();
        try {
            return ResponseEntity.ok(ApiResponse.success(flowService.dryRun(flowId, botId, request.input())));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/{flowId}/publish")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BotFlow>> publish(
            @PathVariable UUID botId, @PathVariable UUID flowId, Principal principal) {
        requireEditor(principal);
        try {
            return ResponseEntity.ok(ApiResponse.success(flowService.publish(flowId, botId, principal.getName())));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/{flowId}/rollback")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BotFlow>> rollback(
            @PathVariable UUID botId, @PathVariable UUID flowId,
            @Valid @RequestBody RollbackRequest request, Principal principal) {
        requireEditor(principal);
        try {
            return ResponseEntity.ok(ApiResponse.success(
                    flowService.rollback(flowId, botId, request.version(), principal.getName())));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/{flowId}/versions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<BotFlowVersion>>> listVersions(
            @PathVariable UUID botId, @PathVariable UUID flowId) {
        requireActiveMember();
        try {
            return ResponseEntity.ok(ApiResponse.success(flowService.listVersions(flowId, botId)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    // ---------- Import / Export ----------

    @GetMapping("/{flowId}/export")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, String>>> exportGraph(
            @PathVariable UUID botId, @PathVariable UUID flowId) {
        requireActiveMember();
        try {
            return ResponseEntity.ok(ApiResponse.success(Map.of("graphJson", flowService.exportGraph(flowId, botId))));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/{flowId}/import")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BotFlow>> importGraph(
            @PathVariable UUID botId, @PathVariable UUID flowId,
            @Valid @RequestBody ImportGraphRequest request, Principal principal) {
        requireEditor(principal);
        try {
            return ResponseEntity.ok(ApiResponse.success(
                    flowService.importGraph(flowId, botId, request.graphJson(), principal.getName())));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    // ---------- DTOs ----------

    public record CreateFlowRequest(
            @NotBlank String name,
            @NotNull String graphJson
    ) {}

    public record UpdateFlowRequest(
            String name,
            String graphJson
    ) {}

    public record DryRunRequest(
            String input
    ) {}

    public record RollbackRequest(
            @NotNull Integer version
    ) {}

    public record ImportGraphRequest(
            @NotBlank String graphJson
    ) {}
}
