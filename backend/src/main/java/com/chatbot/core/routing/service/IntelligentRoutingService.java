package com.chatbot.core.routing.service;

import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.model.AgentWorkload;
import com.chatbot.core.routing.model.RoutingHistory;
import com.chatbot.core.routing.model.RoutingRule;
import com.chatbot.core.routing.repository.AgentWorkloadRepository;
import com.chatbot.core.routing.repository.IntelligentRoutingRuleRepository;
import com.chatbot.core.routing.repository.RoutingHistoryRepository;
import com.chatbot.core.training.model.AgentSkill;
import com.chatbot.core.training.repository.AgentSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntelligentRoutingService {

    private final IntelligentRoutingRuleRepository routingRuleRepository;
    private final AgentWorkloadRepository agentWorkloadRepository;
    private final RoutingHistoryRepository routingHistoryRepository;
    private final AgentSkillRepository agentSkillRepository;
    private final ConversationRepository conversationRepository;
    
    // Round-robin tracking per team
    private final Map<Long, Long> roundRobinIndex = new ConcurrentHashMap<>();

    @Transactional("appTransactionManager")
    public RoutingRuleConfigResponse createRoutingRule(CreateRoutingRuleRequest request) {
        log.info("Creating routing rule: {}", request.name());
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        if (request.targetAgentId() != null
                && agentWorkloadRepository.findByTenantIdAndAgentId(tenantId, request.targetAgentId()).isEmpty()) {
            throw new IllegalArgumentException("Target agent does not belong to tenant");
        }

        RoutingRule routingRule = RoutingRule.builder()
                .name(request.name())
                .description(request.description())
                .ruleType(request.ruleType())
                .priority(request.priority())
                .targetType(request.targetType())
                .targetAgentId(request.targetAgentId())
                .targetTeamId(request.targetTeamId())
                .targetSkillId(request.targetSkillId())
                .conditions(request.conditions())
                .maxConcurrentConversations(request.maxConcurrentConversations())
                .isActive(request. isActive())
                .isDefault(request. isDefault())
                .build();

        routingRule.setTenantId(tenantId);
        RoutingRule saved = routingRuleRepository.save(routingRule);

        log.info("Routing rule created successfully with ID: {}", saved.getId());
        return mapToDto(saved);
    }

    @Transactional("appTransactionManager")
    public RoutingRuleConfigResponse updateRoutingRule(Long id, UpdateRoutingRuleRequest request) {
        log.info("Updating routing rule with ID: {}", id);

        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        RoutingRule routingRule = routingRuleRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("Routing rule not found or access denied"));

        routingRule.setName(request.name());
        routingRule.setDescription(request.description());
        if (request.ruleType() != null) {
            routingRule.setRuleType(request.ruleType());
        }
        if (request.priority() != null) {
            routingRule.setPriority(request.priority());
        }
        if (request.targetType() != null) {
            routingRule.setTargetType(request.targetType());
        }
        routingRule.setTargetAgentId(request.targetAgentId());
        routingRule.setTargetTeamId(request.targetTeamId());
        routingRule.setTargetSkillId(request.targetSkillId());
        routingRule.setConditions(request.conditions());
        routingRule.setMaxConcurrentConversations(request.maxConcurrentConversations());
        if (request. isActive() != null) {
            routingRule.setIsActive(request. isActive());
        }
        if (request. isDefault() != null) {
            routingRule.setIsDefault(request. isDefault());
        }

        RoutingRule updated = routingRuleRepository.save(routingRule);
        log.info("Routing rule updated successfully");
        return mapToDto(updated);
    }

    @Transactional("appTransactionManager")
    public void deleteRoutingRule(Long id) {
        log.info("Deleting routing rule with ID: {}", id);
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        RoutingRule routingRule = routingRuleRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("Routing rule not found or access denied"));
        routingRuleRepository.delete(routingRule);
        log.info("Routing rule deleted successfully");
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public RoutingRuleConfigResponse getRoutingRuleById(Long id) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        RoutingRule routingRule = routingRuleRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("Routing rule not found or access denied"));
        return mapToDto(routingRule);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<RoutingRuleConfigResponse> getAllRoutingRules() {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<RoutingRule> rules = routingRuleRepository.findByTenantIdAndIsActiveTrueOrderByPriorityAsc(tenantId);
        return rules.stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<RoutingRuleConfigResponse> getRoutingRulesByType(RoutingRule.RoutingRuleType ruleType) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<RoutingRule> rules = routingRuleRepository.findByTenantIdAndRuleTypeAndIsActiveTrue(tenantId, ruleType);
        return rules.stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<RoutingRuleConfigResponse> getRoutingRulesByTargetType(RoutingRule.TargetType targetType) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<RoutingRule> rules = routingRuleRepository.findByTenantIdAndTargetTypeAndIsActiveTrue(tenantId, targetType);
        return rules.stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public RoutingRuleConfigResponse getDefaultRoutingRule() {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<RoutingRule> defaultRules = routingRuleRepository.findByTenantIdAndIsActiveTrueAndIsDefaultTrue(tenantId);
        if (!defaultRules.isEmpty()) {
            return mapToDto(defaultRules.get(0));
        }
        return routingRuleRepository.findFirstByTenantIdAndIsActiveTrueOrderByPriorityAsc(tenantId)
                .map(this::mapToDto)
                .orElseThrow(() -> new RuntimeException("No active routing rule found"));
    }

    private RoutingRuleConfigResponse mapToDto(RoutingRule routingRule) {
        return RoutingRuleConfigResponse.builder()
                .id((Long) routingRule.getId())
                .name(routingRule.getName())
                .description(routingRule.getDescription())
                .ruleType(routingRule.getRuleType())
                .priority(routingRule.getPriority())
                .targetType(routingRule.getTargetType())
                .targetAgentId(routingRule.getTargetAgentId())
                .targetTeamId(routingRule.getTargetTeamId())
                .targetSkillId(routingRule.getTargetSkillId())
                .conditions(routingRule.getConditions())
                .maxConcurrentConversations(routingRule.getMaxConcurrentConversations())
                .isActive(routingRule.getIsActive())
                .isDefault(routingRule.getIsDefault())
                .createdAt(routingRule.getCreatedAt())
                .updatedAt(routingRule.getUpdatedAt())
                .build();
    }

    @Transactional("appTransactionManager")
    public RoutingAssignmentResult routeConversation(Long conversationId, Map<String, Object> conversationContext) {
        log.info("Routing conversation {} with context: {}", conversationId, conversationContext);
        
        // Validate inputs
        if (conversationId == null) {
            log.error("conversationId cannot be null");
            return RoutingAssignmentResult.builder()
                    .conversationId(null)
                    .assigned(false)
                    .reason("Invalid input: conversationId is null")
                    .build();
        }
        
        if (conversationContext == null) {
            log.warn("conversationContext is null, using empty context");
            conversationContext = new HashMap<>();
        }
        
        // Get tenant context
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            log.error("TenantContext.getTenantId() returned null - tenant context not set");
            return RoutingAssignmentResult.builder()
                    .conversationId(conversationId)
                    .assigned(false)
                    .reason("Tenant context not set - cannot route without tenant")
                    .build();
        }
        
        try {
            // Get all active routing rules ordered by priority
            List<RoutingRule> rules = routingRuleRepository.findByTenantIdAndIsActiveTrueOrderByPriorityAsc(tenantId);
            
            if (rules.isEmpty()) {
                log.warn("No active routing rules found for tenant {}", tenantId);
                return RoutingAssignmentResult.builder()
                        .conversationId(conversationId)
                        .assigned(false)
                        .reason("No active routing rules")
                        .build();
            }
            
            // Evaluate rules in priority order
            for (RoutingRule rule : rules) {
                if (evaluateConditions(rule.getConditions(), conversationContext)) {
                    return executeRoutingRule(rule, conversationId, conversationContext);
                }
            }
            
            // If no rule matches, use default rule
            RoutingRule defaultRule = rules.stream()
                    .filter(RoutingRule::getIsDefault)
                    .findFirst()
                    .orElse(rules.get(0));
            
            return executeRoutingRule(defaultRule, conversationId, conversationContext);
        } catch (Exception e) {
            log.error("Error routing conversation {}", conversationId, e);
            return RoutingAssignmentResult.builder()
                    .conversationId(conversationId)
                    .assigned(false)
                    .reason("Routing failed: " + e.getMessage())
                    .build();
        }
    }
    
    private boolean evaluateConditions(Map<String, Object> conditions, Map<String, Object> conversationContext) {
        if (conditions == null || conditions.isEmpty()) {
            return true; // No conditions means always match
        }

        // Check for logical operators (AND, OR)
        if (conditions.containsKey("AND")) {
            Object andConditions = conditions.get("AND");
            if (andConditions instanceof List) {
                for (Object cond : (List<?>) andConditions) {
                    if (cond instanceof Map) {
                        if (!evaluateConditions((Map<String, Object>) cond, conversationContext)) {
                            return false;
                        }
                    }
                }
                return true;
            }
        }

        if (conditions.containsKey("OR")) {
            Object orConditions = conditions.get("OR");
            if (orConditions instanceof List) {
                for (Object cond : (List<?>) orConditions) {
                    if (cond instanceof Map) {
                        if (evaluateConditions((Map<String, Object>) cond, conversationContext)) {
                            return true;
                        }
                    }
                }
                return false;
            }
        }

        // Evaluate individual conditions with operators
        for (Map.Entry<String, Object> entry : conditions.entrySet()) {
            String key = entry.getKey();
            Object expectedValue = entry.getValue();

            // Skip logical operators (already handled above)
            if ("AND".equals(key) || "OR".equals(key)) {
                continue;
            }

            Object actualValue = conversationContext.get(key);

            // Parse operator from key (e.g., "age>18", "name contains 'John'")
            // IMPORTANT: Check >= and <= BEFORE > and < to avoid incorrect matching
            if (key.contains(">=")) {
                String[] parts = key.split(java.util.regex.Pattern.quote(">="));
                if (parts.length == 2) {
                    String field = parts[0].trim();
                    actualValue = conversationContext.get(field);
                    if (!evaluateComparison(actualValue, expectedValue, ">=")) {
                        return false;
                    }
                }
            } else if (key.contains("<=")) {
                String[] parts = key.split(java.util.regex.Pattern.quote("<="));
                if (parts.length == 2) {
                    String field = parts[0].trim();
                    actualValue = conversationContext.get(field);
                    if (!evaluateComparison(actualValue, expectedValue, "<=")) {
                        return false;
                    }
                }
            } else if (key.contains(">")) {
                String[] parts = key.split(">");
                if (parts.length == 2) {
                    String field = parts[0].trim();
                    actualValue = conversationContext.get(field);
                    if (!evaluateComparison(actualValue, expectedValue, ">")) {
                        return false;
                    }
                }
            } else if (key.contains("<")) {
                String[] parts = key.split("<");
                if (parts.length == 2) {
                    String field = parts[0].trim();
                    actualValue = conversationContext.get(field);
                    if (!evaluateComparison(actualValue, expectedValue, "<")) {
                        return false;
                    }
                }
            } else if (key.contains("!=")) {
                String[] parts = key.split(java.util.regex.Pattern.quote("!="));
                if (parts.length == 2) {
                    String field = parts[0].trim();
                    actualValue = conversationContext.get(field);
                    if (Objects.equals(actualValue, expectedValue)) {
                        return false;
                    }
                }
            } else if (key.contains(" contains ")) {
                String[] parts = key.split(" contains ");
                if (parts.length == 2) {
                    String field = parts[0].trim();
                    actualValue = conversationContext.get(field);
                    if (!evaluateContains(actualValue, expectedValue)) {
                        return false;
                    }
                }
            } else if (key.contains(" in ")) {
                String[] parts = key.split(" in ");
                if (parts.length == 2) {
                    String field = parts[0].trim();
                    actualValue = conversationContext.get(field);
                    if (!evaluateIn(actualValue, expectedValue)) {
                        return false;
                    }
                }
            } else {
                // Simple equality check
                if (!Objects.equals(expectedValue, actualValue)) {
                    return false;
                }
            }
        }

        return true;
    }

    private boolean evaluateComparison(Object actual, Object expected, String operator) {
        if (actual == null || expected == null) {
            return false;
        }

        try {
            double actualNum = Double.parseDouble(actual.toString());
            double expectedNum = Double.parseDouble(expected.toString());

            switch (operator) {
                case ">":
                    return actualNum > expectedNum;
                case "<":
                    return actualNum < expectedNum;
                case ">=":
                    return actualNum >= expectedNum;
                case "<=":
                    return actualNum <= expectedNum;
                default:
                    return false;
            }
        } catch (NumberFormatException e) {
            log.warn("Failed to compare values: {} {} {}", actual, operator, expected);
            return false;
        }
    }

    private boolean evaluateContains(Object actual, Object expected) {
        if (actual == null || expected == null) {
            return false;
        }
        String actualStr = actual.toString().toLowerCase();
        String expectedStr = expected.toString().toLowerCase();
        return actualStr.contains(expectedStr);
    }

    private boolean evaluateIn(Object actual, Object expected) {
        if (actual == null || expected == null) {
            return false;
        }

        if (expected instanceof List) {
            return ((List<?>) expected).contains(actual);
        } else if (expected.getClass().isArray()) {
            Object[] array = (Object[]) expected;
            for (Object item : array) {
                if (Objects.equals(item, actual)) {
                    return true;
                }
            }
            return false;
        } else {
            // Treat as comma-separated string
            String[] values = expected.toString().split(",");
            for (String value : values) {
                if (value.trim().equals(actual.toString())) {
                    return true;
                }
            }
            return false;
        }
    }
    
    private RoutingAssignmentResult executeRoutingRule(RoutingRule rule, Long conversationId, Map<String, Object> context) {
        log.info("Executing routing rule {} for conversation {}", rule.getName(), conversationId);
        
        Long assignedAgentId = null;
        Long assignedTeamId = null;
        String routingStrategy = rule.getRuleType().name();
        
        switch (rule.getRuleType()) {
            case SKILL_BASED:
                assignedAgentId = routeBySkill(rule, context);
                assignedTeamId = rule.getTargetTeamId();
                break;
            case PRIORITY_BASED:
                assignedAgentId = routeByPriority(rule, context);
                assignedTeamId = rule.getTargetTeamId();
                break;
            case ROUND_ROBIN:
                assignedAgentId = routeByRoundRobin(rule);
                assignedTeamId = rule.getTargetTeamId();
                break;
            case LEAST_BUSY:
                assignedAgentId = routeByLeastBusy(rule);
                assignedTeamId = rule.getTargetTeamId();
                break;
            case CUSTOM:
                assignedAgentId = routeByCustom(rule, context);
                assignedTeamId = rule.getTargetTeamId();
                break;
            default:
                // Default to target agent/team if specified
                assignedAgentId = rule.getTargetAgentId();
                assignedTeamId = rule.getTargetTeamId();
        }

        // Assign conversation to agent if routing succeeded
        if (assignedAgentId != null) {
            assignConversationToAgent(conversationId, assignedAgentId);
        }

        // Save routing history
        saveRoutingHistory(conversationId, assignedAgentId, assignedTeamId, rule, context);

        return RoutingAssignmentResult.builder()
                .conversationId(conversationId)
                .assigned(assignedAgentId != null || assignedTeamId != null)
                .assignedAgentId(assignedAgentId)
                .assignedTeamId(assignedTeamId)
                .routingRuleId((Long) rule.getId())
                .routingStrategy(routingStrategy)
                .assignedAt(DateUtils.nowUtcLocalDateTime())
                .reason("Routing rule matched: " + rule.getName())
                .build();
    }

    private void assignConversationToAgent(Long conversationId, Long agentId) {
        try {
            Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
            Conversation conversation = tenantId != null
                    ? conversationRepository.findByIdAndTenantId(conversationId, tenantId).orElse(null)
                    : null;
            if (conversation != null) {
                conversation.setAgentAssignedId(agentId);
                conversationRepository.save(conversation);
                log.info("Conversation {} assigned to agent {}", conversationId, agentId);

                // Update agent workload
                AgentWorkload agentWorkload = agentWorkloadRepository
                        .findByTenantIdAndAgentIdWithLock(tenantId, agentId)
                        .orElse(null);
                if (agentWorkload != null) {
                    agentWorkload.setActiveConversations(agentWorkload.getActiveConversations() + 1);
                    agentWorkloadRepository.save(agentWorkload);
                    log.info("Agent {} workload updated to {} active conversations",
                            agentId, agentWorkload.getActiveConversations());
                }
            } else {
                log.warn("Conversation {} not found for assignment", conversationId);
            }
        } catch (Exception e) {
            log.error("Failed to assign conversation {} to agent {}", conversationId, agentId, e);
        }
    }
    
    private Long routeBySkill(RoutingRule rule, Map<String, Object> context) {
        log.info("Applying skill-based routing for rule {}", rule.getName());

        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        Long targetSkillId = rule.getTargetSkillId();
        Long targetTeamId = rule.getTargetTeamId();

        // Find agents with the required skill who are available
        List<AgentWorkload> availableAgents = agentWorkloadRepository
                .findByTenantIdAndStatus(tenantId, AgentWorkload.AgentStatus.AVAILABLE)
                .stream()
                .filter(AgentWorkload::isAvailable)
                .filter(agent -> targetTeamId == null || targetTeamId.equals(agent.getTeamId()))
                .collect(Collectors.toList());

        if (availableAgents.isEmpty()) {
            log.warn("No available agents for skill-based routing, applying fallback logic");
            return applyFallbackLogic(rule, "skill-based");
        }

        // Batch fetch all agent skills to avoid N+1 queries
        List<Long> agentIds = availableAgents.stream()
                .map(AgentWorkload::getAgentId)
                .collect(Collectors.toList());
        List<AgentSkill> allSkills = agentSkillRepository.findByAgentIdIn(agentIds);
        
        // Group skills by agent ID for efficient lookup
        Map<Long, List<AgentSkill>> skillsByAgent = allSkills.stream()
                .collect(Collectors.groupingBy(AgentSkill::getAgentId));

        // Real skill matching: Filter agents by skill and proficiency
        List<AgentWorkload> skilledAgents = new ArrayList<>();
        for (AgentWorkload agent : availableAgents) {
            List<AgentSkill> skills = skillsByAgent.getOrDefault(agent.getAgentId(), new ArrayList<>());

            boolean hasRequiredSkill = skills.stream()
                    .anyMatch(skill -> matchesTargetSkill(skill, targetSkillId));

            if (hasRequiredSkill) {
                skilledAgents.add(agent);
                log.debug("Agent {} has required skill", agent.getAgentId());
            }
        }

        // If a specific skill was required but no agent has it, use the standard
        // fallback chain (target agent -> target team -> any available agent)
        // instead of silently assigning an unskilled agent.
        if (targetSkillId != null && skilledAgents.isEmpty()) {
            log.warn("No available agent has skill category ordinal {} for rule {}, applying fallback logic",
                    targetSkillId, rule.getName());
            return applyFallbackLogic(rule, "skill-based");
        }

        List<AgentWorkload> candidateAgents = skilledAgents.isEmpty() ? availableAgents : skilledAgents;

        // Select agent with highest skill score and lowest workload
        AgentWorkload selectedAgent = candidateAgents.stream()
                .max(Comparator.comparingInt(agent -> {
                    // Calculate composite score: skill score - workload penalty
                    List<AgentSkill> agentSkills = skillsByAgent.getOrDefault(agent.getAgentId(), new ArrayList<>());
                    int skillScore = getAgentSkillScore(agentSkills, targetSkillId);
                    int workloadPenalty = agent.getActiveConversations() * 10;
                    return skillScore - workloadPenalty;
                }))
                .orElse(candidateAgents.stream()
                        .min(Comparator.comparingInt(AgentWorkload::getActiveConversations))
                        .orElse(availableAgents.get(0)));

        log.info("Selected agent {} with {} active conversations for skill-based routing",
                selectedAgent.getAgentId(), selectedAgent.getActiveConversations());

        return selectedAgent.getAgentId();
    }

    /**
     * targetSkillId references the ordinal of {@link AgentSkill.SkillCategory}.
     * Returns true when no specific skill is required (targetSkillId == null).
     */
    private boolean matchesTargetSkill(AgentSkill skill, Long targetSkillId) {
        if (targetSkillId == null) {
            return true;
        }
        AgentSkill.SkillCategory category = skill.getSkillCategory();
        return category != null && category.ordinal() == targetSkillId;
    }

    private int getAgentSkillScore(List<AgentSkill> skills, Long targetSkillId) {
        if (targetSkillId != null) {
            return skills.stream()
                    .filter(skill -> matchesTargetSkill(skill, targetSkillId))
                    .mapToInt(AgentSkill::getScore)
                    .findFirst()
                    .orElse(50); // Default score if no matching skill
        }
        return (int) skills.stream()
                .mapToInt(AgentSkill::getScore)
                .average()
                .orElse(50); // Average score across all skills
    }
    
    private Long routeByPriority(RoutingRule rule, Map<String, Object> context) {
        log.info("Applying priority-based routing for rule {}", rule.getName());
        
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        Long targetTeamId = rule.getTargetTeamId();
        
        // Find available agents ordered by priority score
        List<AgentWorkload> availableAgents = agentWorkloadRepository
                .findAvailableAgentsByPriority(tenantId, AgentWorkload.AgentStatus.AVAILABLE)
                .stream()
                .filter(AgentWorkload::isAvailable)
                .filter(agent -> targetTeamId == null || targetTeamId.equals(agent.getTeamId()))
                .collect(Collectors.toList());
        
        if (availableAgents.isEmpty()) {
            log.warn("No available agents for priority-based routing, applying fallback logic");
            return applyFallbackLogic(rule, "priority-based");
        }
        
        // Select agent with highest priority score
        AgentWorkload selectedAgent = availableAgents.stream()
                .max(Comparator.comparingInt(AgentWorkload::getPriorityScore))
                .orElse(availableAgents.get(0));
        
        log.info("Selected agent {} with priority score {}", 
                selectedAgent.getAgentId(), selectedAgent.getPriorityScore());
        
        return selectedAgent.getAgentId();
    }
    
    private Long routeByRoundRobin(RoutingRule rule) {
        log.info("Applying round-robin routing for rule {}", rule.getName());
        
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        Long targetTeamId = rule.getTargetTeamId();
        
        // Find all available agents in the team (if teamId specified) or all available agents
        List<AgentWorkload> availableAgents;
        if (targetTeamId != null) {
            availableAgents = agentWorkloadRepository
                    .findByTenantIdAndStatus(tenantId, AgentWorkload.AgentStatus.AVAILABLE)
                    .stream()
                    .filter(agent -> targetTeamId.equals(agent.getTeamId()))
                    .filter(AgentWorkload::isAvailable)
                    .collect(Collectors.toList());
            log.info("Found {} available agents in team {}", availableAgents.size(), targetTeamId);
        } else {
            availableAgents = agentWorkloadRepository
                    .findByTenantIdAndStatus(tenantId, AgentWorkload.AgentStatus.AVAILABLE)
                    .stream()
                    .filter(AgentWorkload::isAvailable)
                    .collect(Collectors.toList());
            log.info("Found {} available agents (no team filter)", availableAgents.size());
        }
        
        if (availableAgents.isEmpty()) {
            log.warn("No available agents for round-robin routing, applying fallback logic");
            return applyFallbackLogic(rule, "round-robin");
        }
        
        // Get and update round-robin index atomically in one operation
        Long teamKey = targetTeamId != null ? targetTeamId : 0L;
        long[] result = new long[2]; // [currentIndex, nextIndex]
        
        roundRobinIndex.compute(teamKey, (k, v) -> {
            long current = v == null ? 0L : v;
            result[0] = current; // Store current index for selection
            result[1] = current + 1; // Store next index for update
            return current + 1; // Update to next index
        });
        
        long currentIndex = result[0];
        
        // Select agent using round-robin
        int selectedIndex = (int) (currentIndex % availableAgents.size());
        AgentWorkload selectedAgent = availableAgents.get(selectedIndex);
        
        log.info("Round-robin selected agent {} (index {}/{})", 
                selectedAgent.getAgentId(), selectedIndex, availableAgents.size());
        
        return selectedAgent.getAgentId();
    }
    private Long routeByLeastBusy(RoutingRule rule) {
        log.info("Applying least-busy routing for rule {}", rule.getName());
        
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        Long targetTeamId = rule.getTargetTeamId();
        
        // Find available agents ordered by workload (ascending)
        List<AgentWorkload> availableAgents = agentWorkloadRepository
                .findAvailableAgentsByWorkload(tenantId, AgentWorkload.AgentStatus.AVAILABLE)
                .stream()
                .filter(agent -> targetTeamId == null || targetTeamId.equals(agent.getTeamId()))
                .collect(Collectors.toList());
        
        if (availableAgents.isEmpty()) {
            log.warn("No available agents for least-busy routing, applying fallback logic");
            return applyFallbackLogic(rule, "least-busy");
        }
        
        // Select agent with lowest workload percentage
        AgentWorkload selectedAgent = availableAgents.stream()
                .min(Comparator.comparingDouble(AgentWorkload::getWorkloadPercentage))
                .orElse(availableAgents.get(0));
        
        log.info("Selected agent {} with workload percentage {}", 
                selectedAgent.getAgentId(), selectedAgent.getWorkloadPercentage());
        
        return selectedAgent.getAgentId();
    }
    
    private Long routeByCustom(RoutingRule rule, Map<String, Object> context) {
        // Custom routing logic based on rule conditions
        log.info("Applying custom routing for rule {}", rule.getName());
        
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        Long targetTeamId = rule.getTargetTeamId();
        
        // Custom routing can use conditions to determine selection criteria
        // For example: conditions might specify "priority > 80" or "workload < 5"
        
        List<AgentWorkload> availableAgents = agentWorkloadRepository
                .findByTenantIdAndStatus(tenantId, AgentWorkload.AgentStatus.AVAILABLE)
                .stream()
                .filter(AgentWorkload::isAvailable)
                .filter(agent -> targetTeamId == null || targetTeamId.equals(agent.getTeamId()))
                .collect(Collectors.toList());
        
        if (availableAgents.isEmpty()) {
            log.warn("No available agents for custom routing, applying fallback logic");
            return applyFallbackLogic(rule, "custom");
        }
        
        // Apply custom conditions if specified
        if (rule.getConditions() != null && !rule.getConditions().isEmpty()) {
            // Filter agents based on custom conditions
            List<AgentWorkload> filteredAgents = availableAgents.stream()
                    .filter(agent -> evaluateAgentConditions(agent, rule.getConditions()))
                    .collect(Collectors.toList());
            
            if (!filteredAgents.isEmpty()) {
                availableAgents = filteredAgents;
                log.info("Custom conditions filtered to {} agents", availableAgents.size());
            }
        }
        
        // Select agent with lowest workload from filtered list
        AgentWorkload selectedAgent = availableAgents.stream()
                .min(Comparator.comparingInt(AgentWorkload::getActiveConversations))
                .orElse(availableAgents.get(0));
        
        log.info("Custom routing selected agent {} with {} active conversations",
                selectedAgent.getAgentId(), selectedAgent.getActiveConversations());
        
        return selectedAgent.getAgentId();
    }
    
    private boolean evaluateAgentConditions(AgentWorkload agent, Map<String, Object> conditions) {
        // Evaluate custom conditions against agent attributes
        Map<String, Object> agentContext = new HashMap<>();
        agentContext.put("priorityScore", agent.getPriorityScore());
        agentContext.put("activeConversations", agent.getActiveConversations());
        agentContext.put("maxConcurrentConversations", agent.getMaxConcurrentConversations());
        agentContext.put("workloadPercentage", agent.getWorkloadPercentage());
        agentContext.put("status", agent.getStatus().name());
        agentContext.put("teamId", agent.getTeamId());
        
        return evaluateConditions(conditions, agentContext);
    }

    private Long applyFallbackLogic(RoutingRule rule, String routingType) {
        log.info("Applying fallback logic for {} routing", routingType);

        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();

        // Fallback 1: Try target agent if specified
        if (rule.getTargetAgentId() != null) {
            AgentWorkload targetAgent = agentWorkloadRepository
                    .findByTenantIdAndAgentId(tenantId, rule.getTargetAgentId())
                    .orElse(null);
            if (targetAgent != null && targetAgent. isAvailable()) {
                log.info("Fallback: Using target agent {}", rule.getTargetAgentId());
                return rule.getTargetAgentId();
            }
        }

        // Fallback 2: Try target team if specified
        if (rule.getTargetTeamId() != null) {
            List<AgentWorkload> teamAgents = agentWorkloadRepository
                    .findByTenantIdAndTeamId(tenantId, rule.getTargetTeamId())
                    .stream()
                    .filter(AgentWorkload::isAvailable)
                    .collect(Collectors.toList());
            if (!teamAgents.isEmpty()) {
                AgentWorkload selected = teamAgents.stream()
                        .min(Comparator.comparingInt(AgentWorkload::getActiveConversations))
                        .orElse(teamAgents.get(0));
                log.info("Fallback: Using team agent {} from team {}", selected.getAgentId(), rule.getTargetTeamId());
                return selected.getAgentId();
            }
        }

        // Fallback 3: Try any available agent in tenant
        List<AgentWorkload> allAvailableAgents = agentWorkloadRepository
                .findByTenantIdAndStatus(tenantId, AgentWorkload.AgentStatus.AVAILABLE)
                .stream()
                .filter(AgentWorkload::isAvailable)
                .collect(Collectors.toList());
        if (!allAvailableAgents.isEmpty()) {
            AgentWorkload selected = allAvailableAgents.stream()
                    .min(Comparator.comparingInt(AgentWorkload::getActiveConversations))
                    .orElse(allAvailableAgents.get(0));
            log.info("Fallback: Using any available agent {}", selected.getAgentId());
            return selected.getAgentId();
        }

        // Fallback 4: No agents available - return null to indicate routing failure
        log.error("Fallback failed: No agents available for routing");
        return null;
    }
    
    private void saveRoutingHistory(Long conversationId, Long assignedAgentId, Long assignedTeamId, 
                                    RoutingRule rule, Map<String, Object> context) {
        try {
            Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
            
            RoutingHistory history = RoutingHistory.builder()
                    .tenantId(tenantId)
                    .conversationId(conversationId)
                    .assignedAgentId(assignedAgentId)
                    .assignedTeamId(assignedTeamId)
                    .routingRuleId((Long) rule.getId())
                    .routingStrategy(rule.getRuleType().name())
                    .conditions(rule.getConditions() != null ? rule.getConditions().toString() : null)
                    .assigned(assignedAgentId != null || assignedTeamId != null)
                    .reason("Routing rule matched: " + rule.getName())
                    .build();
            
            routingHistoryRepository.save(history);
            log.info("Routing history saved for conversation {}", conversationId);
        } catch (Exception e) {
            log.error("Failed to save routing history for conversation {}", conversationId, e);
            // Don't throw exception - routing should continue even if history save fails
        }
    }
    
    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<RoutingAssignmentResult> getRoutingHistory(Long conversationId) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<RoutingHistory> historyList = routingHistoryRepository
                .findByTenantIdAndConversationIdOrderByCreatedAtDesc(tenantId, conversationId);
        
        return historyList.stream()
                .map(history -> RoutingAssignmentResult.builder()
                        .conversationId(history.getConversationId())
                        .assigned(history.getAssigned())
                        .assignedAgentId(history.getAssignedAgentId())
                        .assignedTeamId(history.getAssignedTeamId())
                        .routingRuleId(history.getRoutingRuleId())
                        .routingStrategy(history.getRoutingStrategy())
                        .assignedAt(history.getCreatedAt())
                        .reason(history.getReason())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<AgentWorkloadDto> getAgentWorkloads(String status, String search) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<AgentWorkload> workloads;
        
        if (status != null && !status.isEmpty()) {
            try {
                AgentWorkload.AgentStatus agentStatus = AgentWorkload.AgentStatus.valueOf(status.toUpperCase());
                workloads = agentWorkloadRepository.findByTenantIdAndStatus(tenantId, agentStatus);
            } catch (IllegalArgumentException e) {
                workloads = agentWorkloadRepository.findByTenantId(tenantId);
            }
        } else {
            workloads = agentWorkloadRepository.findByTenantId(tenantId);
        }
        
        // Filter by search if provided
        if (search != null && !search.isEmpty()) {
            String searchLower = search.toLowerCase();
            workloads = workloads.stream()
                    .filter(w -> {
                        // We would need to join with user/team data for proper search
                        // For now, filter by agent ID or team ID
                        return String.valueOf(w.getAgentId()).contains(searchLower) ||
                               String.valueOf(w.getTeamId()).contains(searchLower);
                    })
                    .collect(Collectors.toList());
        }
        
        // Sort by priority score descending
        workloads.sort((a, b) -> Integer.compare(b.getPriorityScore(), a.getPriorityScore()));
        
        return workloads.stream()
                .map(this::convertToAgentWorkloadDto)
                .collect(Collectors.toList());
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public AgentWorkloadDto getAgentWorkloadById(Long agentId) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        AgentWorkload workload = agentWorkloadRepository.findByTenantIdAndAgentId(tenantId, agentId)
                .orElseThrow(() -> new RuntimeException("Agent workload not found for agent ID: " + agentId));
        
        return convertToAgentWorkloadDto(workload);
    }

    @Transactional("appTransactionManager")
    public RoutingAssignmentResult assignConversationToAgent(Long conversationId, Long agentId, String reason) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        
        // Get conversation (tenant-scoped)
        Conversation conversation = conversationRepository.findByIdAndTenantId(conversationId, tenantId)
                .orElseThrow(() -> new RuntimeException("Conversation not found: " + conversationId));
        
        // Get agent workload
        AgentWorkload workload = agentWorkloadRepository.findByTenantIdAndAgentId(tenantId, agentId)
                .orElseThrow(() -> new RuntimeException("Agent workload not found for agent ID: " + agentId));
        
        // Check if agent is available
        if (!workload. isAvailable()) {
            throw new RuntimeException("Agent is not available for assignment");
        }
        
        // Assign conversation to agent
        conversation.setAgentAssignedId(agentId);
        conversation.setStatus(ConversationStatus.ACTIVE_AGENT);
        conversationRepository.save(conversation);
        
        // Increment agent workload
        workload.setActiveConversations(workload.getActiveConversations() + 1);
        workload.setLastActivityAt(DateUtils.nowUtcLocalDateTime());
        agentWorkloadRepository.save(workload);
        
        // Create routing history
        RoutingHistory history = RoutingHistory.builder()
                .tenantId(tenantId)
                .conversationId(conversationId)
                .assignedAgentId(agentId)
                .routingStrategy("MANUAL_ASSIGNMENT")
                .assigned(true)
                .reason(reason != null ? reason : "Manually assigned to agent")
                .build();
        routingHistoryRepository.save(history);
        
        log.info("Conversation {} manually assigned to agent {}", conversationId, agentId);
        
        return RoutingAssignmentResult.builder()
                .conversationId(conversationId)
                .assigned(true)
                .assignedAgentId(agentId)
                .routingStrategy("MANUAL_ASSIGNMENT")
                .assignedAt(DateUtils.nowUtcLocalDateTime())
                .reason(reason != null ? reason : "Manually assigned to agent")
                .build();
    }

    private AgentWorkloadDto convertToAgentWorkloadDto(AgentWorkload workload) {
        return AgentWorkloadDto.builder()
                .id(workload.getId())
                .tenantId(workload.getTenantId())
                .agentId(workload.getAgentId())
                .teamId(workload.getTeamId())
                .activeConversations(workload.getActiveConversations())
                .maxConcurrentConversations(workload.getMaxConcurrentConversations())
                .status(workload.getStatus().name())
                .priorityScore(workload.getPriorityScore())
                .lastActivityAt(workload.getLastActivityAt())
                .createdAt(workload.getCreatedAt())
                .updatedAt(workload.getUpdatedAt())
                .workloadPercentage(workload.getWorkloadPercentage())
                .isAvailable(workload. isAvailable())
                .availableSlots(workload.getMaxConcurrentConversations() - workload.getActiveConversations())
                .build();
    }
}
