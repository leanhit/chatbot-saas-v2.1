package com.chatbot.core.penny.flow.service;

import com.chatbot.core.penny.flow.dto.FlowGraph;
import com.chatbot.core.penny.flow.model.BotFlow;
import com.chatbot.core.penny.flow.model.BotFlowVersion;
import com.chatbot.core.penny.flow.repository.BotFlowRepository;
import com.chatbot.core.penny.flow.repository.BotFlowVersionRepository;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * BotFlowService — CRUD draft, publish, rollback, import/export (Epic 3.3).
 * Tenant-scoped; publish chỉ khi validation pass; mọi publish/rollback có audit.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BotFlowService {

    private final BotFlowRepository flowRepository;
    private final BotFlowVersionRepository versionRepository;
    private final PennyBotRepository pennyBotRepository;
    private final FlowValidationService validationService;
    private final FlowSandboxService sandboxService;
    private final TenantAuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    // ---------- CRUD ----------

    @Transactional("messageTransactionManager")
    public BotFlow createFlow(UUID botId, String name, String graphJson, String actor) {
        Long tenantId = requireTenant();
        validateBot(botId, tenantId);
        parseGraph(graphJson); // validate JSON parseable

        BotFlow flow = BotFlow.builder()
                .id(UUID.randomUUID())
                .botId(botId)
                .tenantId(tenantId)
                .name(name)
                .status(BotFlow.Status.DRAFT)
                .draftGraph(graphJson)
                .currentVersion(0)
                .build();
        BotFlow saved = flowRepository.save(flow);
        auditLogService.logActionAsync(tenantId, actor, "BOT_FLOW_CREATE",
                "flow=" + saved.getId() + " name=" + name);
        return saved;
    }

    @Transactional("messageTransactionManager")
    public Optional<BotFlow> updateDraft(UUID flowId, UUID botId, String name, String graphJson, String actor) {
        Long tenantId = requireTenant();
        Optional<BotFlow> opt = flowRepository.findByIdAndBotIdAndTenantId(flowId, botId, tenantId);
        if (opt.isEmpty()) return Optional.empty();
        BotFlow flow = opt.get();
        if (name != null && !name.isBlank()) flow.setName(name);
        if (graphJson != null) {
            parseGraph(graphJson); // validate JSON parseable
            flow.setDraftGraph(graphJson);
        }
        flow.setUpdatedAt(LocalDateTime.now());
        BotFlow saved = flowRepository.save(flow);
        auditLogService.logActionAsync(tenantId, actor, "BOT_FLOW_UPDATE_DRAFT",
                "flow=" + flowId);
        return Optional.of(saved);
    }

    public List<BotFlow> listFlows(UUID botId) {
        Long tenantId = requireTenant();
        return flowRepository.findByBotIdAndTenantIdOrderByUpdatedAtDesc(botId, tenantId);
    }

    public Optional<BotFlow> getFlow(UUID flowId, UUID botId) {
        Long tenantId = requireTenant();
        return flowRepository.findByIdAndBotIdAndTenantId(flowId, botId, tenantId);
    }

    @Transactional("messageTransactionManager")
    public boolean deleteFlow(UUID flowId, UUID botId, String actor) {
        Long tenantId = requireTenant();
        Optional<BotFlow> opt = flowRepository.findByIdAndBotIdAndTenantId(flowId, botId, tenantId);
        if (opt.isEmpty()) return false;
        flowRepository.delete(opt.get());
        auditLogService.logActionAsync(tenantId, actor, "BOT_FLOW_DELETE", "flow=" + flowId);
        return true;
    }

    // ---------- Validate / Publish / Rollback ----------

    public FlowValidationService.ValidationResult validate(UUID flowId, UUID botId) {
        BotFlow flow = getFlowOrThrow(flowId, botId);
        FlowGraph graph = parseGraph(flow.getDraftGraph());
        return validationService.validate(graph);
    }

    public FlowSandboxService.DryRunResult dryRun(UUID flowId, UUID botId, String input) {
        BotFlow flow = getFlowOrThrow(flowId, botId);
        FlowGraph graph = parseGraph(flow.getDraftGraph());
        return sandboxService.dryRun(graph, input);
    }

    @Transactional("messageTransactionManager")
    public BotFlow publish(UUID flowId, UUID botId, String actor) {
        Long tenantId = requireTenant();
        BotFlow flow = getFlowOrThrow(flowId, botId);
        FlowGraph graph = parseGraph(flow.getDraftGraph());
        FlowValidationService.ValidationResult result = validationService.validate(graph);
        if (!result.valid()) {
            throw new IllegalStateException("Flow validation failed: " + String.join("; ", result.errors()));
        }

        int newVersion = flow.getCurrentVersion() + 1;
        versionRepository.save(BotFlowVersion.builder()
                .id(UUID.randomUUID())
                .flowId(flow.getId())
                .version(newVersion)
                .graphJson(flow.getDraftGraph())
                .action(BotFlowVersion.Action.PUBLISH)
                .publishedBy(actor)
                .build());

        flow.setStatus(BotFlow.Status.PUBLISHED);
        flow.setCurrentVersion(newVersion);
        flow.setPublishedAt(LocalDateTime.now());
        flow.setPublishedBy(actor);
        flow.setUpdatedAt(LocalDateTime.now());
        BotFlow saved = flowRepository.save(flow);
        auditLogService.logActionAsync(tenantId, actor, "BOT_FLOW_PUBLISH",
                "flow=" + flowId + " version=" + newVersion);
        return saved;
    }

    @Transactional("messageTransactionManager")
    public BotFlow rollback(UUID flowId, UUID botId, int targetVersion, String actor) {
        Long tenantId = requireTenant();
        BotFlow flow = getFlowOrThrow(flowId, botId);
        BotFlowVersion target = versionRepository.findByFlowIdAndVersion(flow.getId(), targetVersion)
                .orElseThrow(() -> new IllegalArgumentException("Version not found: " + targetVersion));

        // Restore graph vào draft rồi publish như version mới (audit ROLLBACK)
        flow.setDraftGraph(target.getGraphJson());
        int newVersion = flow.getCurrentVersion() + 1;
        versionRepository.save(BotFlowVersion.builder()
                .id(UUID.randomUUID())
                .flowId(flow.getId())
                .version(newVersion)
                .graphJson(target.getGraphJson())
                .action(BotFlowVersion.Action.ROLLBACK)
                .publishedBy(actor)
                .build());

        flow.setStatus(BotFlow.Status.PUBLISHED);
        flow.setCurrentVersion(newVersion);
        flow.setPublishedAt(LocalDateTime.now());
        flow.setPublishedBy(actor);
        flow.setUpdatedAt(LocalDateTime.now());
        BotFlow saved = flowRepository.save(flow);
        auditLogService.logActionAsync(tenantId, actor, "BOT_FLOW_ROLLBACK",
                "flow=" + flowId + " from_version=" + targetVersion + " to_version=" + newVersion);
        return saved;
    }

    public List<BotFlowVersion> listVersions(UUID flowId, UUID botId) {
        BotFlow flow = getFlowOrThrow(flowId, botId);
        return versionRepository.findByFlowIdOrderByVersionDesc(flow.getId());
    }

    // ---------- Import / Export ----------

    /** Export graph JSON của draft (typed JSON, không chứa class/script). */
    public String exportGraph(UUID flowId, UUID botId) {
        BotFlow flow = getFlowOrThrow(flowId, botId);
        return flow.getDraftGraph();
    }

    /** Import graph JSON vào draft (validate parseable + schema typed). */
    @Transactional("messageTransactionManager")
    public BotFlow importGraph(UUID flowId, UUID botId, String graphJson, String actor) {
        Long tenantId = requireTenant();
        BotFlow flow = getFlowOrThrow(flowId, botId);
        parseGraph(graphJson);
        flow.setDraftGraph(graphJson);
        flow.setUpdatedAt(LocalDateTime.now());
        BotFlow saved = flowRepository.save(flow);
        auditLogService.logActionAsync(tenantId, actor, "BOT_FLOW_IMPORT", "flow=" + flowId);
        return saved;
    }

    // ---------- helpers ----------

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found");
        }
        return tenantId;
    }

    private void validateBot(UUID botId, Long tenantId) {
        pennyBotRepository.findByIdAndTenantId(botId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Bot not found or does not belong to your tenant"));
    }

    private BotFlow getFlowOrThrow(UUID flowId, UUID botId) {
        Long tenantId = requireTenant();
        return flowRepository.findByIdAndBotIdAndTenantId(flowId, botId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Flow not found"));
    }

    private FlowGraph parseGraph(String graphJson) {
        if (graphJson == null || graphJson.isBlank()) {
            throw new IllegalArgumentException("Graph JSON is empty");
        }
        try {
            return objectMapper.readValue(graphJson, FlowGraph.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid flow graph JSON: " + e.getMessage());
        }
    }
}
