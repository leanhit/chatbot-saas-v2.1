package com.chatbot.core.routing.service;

import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.notification.websocket.NotificationWebSocketHandler;
import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.model.EscalationHistory;
import com.chatbot.core.routing.model.EscalationRule;
import com.chatbot.core.routing.repository.EscalationHistoryRepository;
import com.chatbot.core.routing.repository.IntelligentEscalationRuleRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntelligentEscalationService {

    private final IntelligentEscalationRuleRepository escalationRuleRepository;
    private final EscalationHistoryRepository escalationHistoryRepository;
    private final ConversationRepository conversationRepository;
    private final NotificationWebSocketHandler notificationWebSocketHandler;
    private final ObjectMapper objectMapper;

    @Transactional("appTransactionManager")
    public EscalationRuleResponse createEscalationRule(CreateEscalationRuleRequest request) {
        log.info("Creating escalation rule: {}", request.name());

        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }

        EscalationRule escalationRule = EscalationRule.builder()
                .name(request.name())
                .description(request.description())
                .triggerType(request.triggerType())
                .triggerValue(request.triggerValue())
                .thresholdValue(request.thresholdValue())
                .timeThresholdMinutes(request.timeThresholdMinutes())
                .conditions(request.conditions())
                .escalationAction(request.escalationAction())
                .escalateToAgentId(request.escalateToAgentId())
                .escalateToTeamId(request.escalateToTeamId())
                .escalateToSupervisor(request.escalateToSupervisor())
                .notifySupervisor(request.notifySupervisor())
                .priority(request.priority())
                .isActive(request. isActive())
                .build();

        escalationRule.setTenantId(com.chatbot.core.kernel.tenant.TenantContext.getTenantId());
        EscalationRule saved = escalationRuleRepository.save(escalationRule);

        log.info("Escalation rule created successfully with ID: {}", saved.getId());
        return mapToDto(saved);
    }

    @Transactional("appTransactionManager")
    public EscalationRuleResponse updateEscalationRule(Long id, UpdateEscalationRuleRequest request) {
        log.info("Updating escalation rule with ID: {}", id);

        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        EscalationRule escalationRule = escalationRuleRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("Escalation rule not found or access denied"));

        escalationRule.setName(request.name());
        escalationRule.setDescription(request.description());
        if (request.triggerType() != null) {
            escalationRule.setTriggerType(request.triggerType());
        }
        escalationRule.setTriggerValue(request.triggerValue());
        escalationRule.setThresholdValue(request.thresholdValue());
        escalationRule.setTimeThresholdMinutes(request.timeThresholdMinutes());
        escalationRule.setConditions(request.conditions());
        if (request.escalationAction() != null) {
            escalationRule.setEscalationAction(request.escalationAction());
        }
        escalationRule.setEscalateToAgentId(request.escalateToAgentId());
        escalationRule.setEscalateToTeamId(request.escalateToTeamId());
        if (request.escalateToSupervisor() != null) {
            escalationRule.setEscalateToSupervisor(request.escalateToSupervisor());
        }
        if (request.notifySupervisor() != null) {
            escalationRule.setNotifySupervisor(request.notifySupervisor());
        }
        if (request.priority() != null) {
            escalationRule.setPriority(request.priority());
        }
        if (request. isActive() != null) {
            escalationRule.setIsActive(request. isActive());
        }

        EscalationRule updated = escalationRuleRepository.save(escalationRule);
        log.info("Escalation rule updated successfully");
        return mapToDto(updated);
    }

    @Transactional("appTransactionManager")
    public void deleteEscalationRule(Long id) {
        log.info("Deleting escalation rule with ID: {}", id);
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        EscalationRule escalationRule = escalationRuleRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("Escalation rule not found or access denied"));
        escalationRuleRepository.delete(escalationRule);
        log.info("Escalation rule deleted successfully");
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public EscalationRuleResponse getEscalationRuleById(Long id) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        EscalationRule escalationRule = escalationRuleRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("Escalation rule not found or access denied"));
        return mapToDto(escalationRule);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<EscalationRuleResponse> getAllEscalationRules() {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<EscalationRule> rules = escalationRuleRepository.findByTenantIdAndIsActiveTrueOrderByPriorityAsc(tenantId);
        return rules.stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<EscalationRuleResponse> getEscalationRulesByTriggerType(EscalationRule.TriggerType triggerType) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<EscalationRule> rules = escalationRuleRepository.findByTenantIdAndTriggerTypeAndIsActiveTrue(tenantId, triggerType);
        return rules.stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<EscalationRuleResponse> getEscalationRulesByAction(EscalationRule.EscalationAction action) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<EscalationRule> rules = escalationRuleRepository.findByTenantIdAndEscalationActionAndIsActiveTrue(tenantId, action);
        return rules.stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    private EscalationRuleResponse mapToDto(EscalationRule escalationRule) {
        return EscalationRuleResponse.builder()
                .id((Long) escalationRule.getId())
                .name(escalationRule.getName())
                .description(escalationRule.getDescription())
                .triggerType(escalationRule.getTriggerType())
                .triggerValue(escalationRule.getTriggerValue())
                .thresholdValue(escalationRule.getThresholdValue())
                .timeThresholdMinutes(escalationRule.getTimeThresholdMinutes())
                .conditions(escalationRule.getConditions())
                .escalationAction(escalationRule.getEscalationAction())
                .escalateToAgentId(escalationRule.getEscalateToAgentId())
                .escalateToTeamId(escalationRule.getEscalateToTeamId())
                .escalateToSupervisor(escalationRule.getEscalateToSupervisor())
                .notifySupervisor(escalationRule.getNotifySupervisor())
                .priority(escalationRule.getPriority())
                .isActive(escalationRule.getIsActive())
                .createdAt(escalationRule.getCreatedAt())
                .updatedAt(escalationRule.getUpdatedAt())
                .build();
    }

    @Transactional("appTransactionManager")
    public EscalationResult evaluateEscalation(Long conversationId, EscalationContext context) {
        log.info("Evaluating escalation for conversation {} with context: {}", conversationId, context);
        
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        
        // Get all active escalation rules ordered by priority
        List<EscalationRule> rules = escalationRuleRepository.findByTenantIdAndIsActiveTrueOrderByPriorityAsc(tenantId);
        
        if (rules.isEmpty()) {
            log.warn("No active escalation rules found for tenant {}", tenantId);
            return EscalationResult.builder()
                    .conversationId(conversationId)
                    .escalated(false)
                    .reason("No active escalation rules")
                    .build();
        }
        
        // Evaluate rules in priority order
        for (EscalationRule rule : rules) {
            if (shouldEscalate(rule, context)) {
                return executeEscalation(rule, conversationId, context);
            }
        }
        
        return EscalationResult.builder()
                .conversationId(conversationId)
                .escalated(false)
                .reason("No escalation rules matched")
                .build();
    }
    
    private boolean shouldEscalate(EscalationRule rule, EscalationContext context) {
        log.info("Checking escalation rule {} for trigger type {}", rule.getName(), rule.getTriggerType());
        
        switch (rule.getTriggerType()) {
            case WAIT_TIME_EXCEEDED:
                return checkWaitTimeExceeded(rule, context);
            case NO_RESPONSE:
                return checkNoResponse(rule, context);
            case LOW_CUSTOMER_SATISFACTION:
                return checkLowCustomerSatisfaction(rule, context);
            case HIGH_PRIORITY_CUSTOMER:
                return checkHighPriorityCustomer(rule, context);
            case CUSTOMER_TIER:
                return checkCustomerTier(rule, context);
            case CUSTOM_CONDITION:
                return checkCustomCondition(rule, context);
            default:
                return false;
        }
    }
    
    private boolean checkWaitTimeExceeded(EscalationRule rule, EscalationContext context) {
        if (context.waitTimeMinutes() == null) {
            return false;
        }
        
        Integer threshold = rule.getTimeThresholdMinutes();
        if (threshold == null) {
            threshold = rule.getThresholdValue();
        }
        
        return context.waitTimeMinutes() >= threshold;
    }
    
    private boolean checkNoResponse(EscalationRule rule, EscalationContext context) {
        if (context.lastResponseTime() == null) {
            return false;
        }
        
        long minutesSinceResponse = ChronoUnit.MINUTES.between(context.lastResponseTime(), DateUtils.nowUtcLocalDateTime());
        Integer threshold = rule.getTimeThresholdMinutes();
        if (threshold == null) {
            threshold = rule.getThresholdValue();
        }
        
        return minutesSinceResponse >= threshold;
    }
    
    private boolean checkLowCustomerSatisfaction(EscalationRule rule, EscalationContext context) {
        if (context.customerSatisfactionScore() == null) {
            return false;
        }
        
        Integer threshold = rule.getThresholdValue();
        return context.customerSatisfactionScore() <= threshold;
    }
    
    private boolean checkHighPriorityCustomer(EscalationRule rule, EscalationContext context) {
        if (context.customerPriority() == null) {
            return false;
        }
        
        String expectedPriority = rule.getTriggerValue();
        return expectedPriority != null && expectedPriority.equalsIgnoreCase(context.customerPriority());
    }
    
    private boolean checkCustomerTier(EscalationRule rule, EscalationContext context) {
        if (context.customerTier() == null) {
            return false;
        }
        
        String expectedTier = rule.getTriggerValue();
        return expectedTier != null && expectedTier.equalsIgnoreCase(context.customerTier());
    }
    
    private boolean checkCustomCondition(EscalationRule rule, EscalationContext context) {
        if (rule.getConditions() == null || rule.getConditions().isEmpty()) {
            return false;
        }
        
        // Evaluate custom conditions
        for (Map.Entry<String, Object> entry : rule.getConditions().entrySet()) {
            String key = entry.getKey();
            Object expectedValue = entry.getValue();
            Object actualValue = context.customData().get(key);
            
            if (!Objects.equals(expectedValue, actualValue)) {
                return false;
            }
        }
        
        return true;
    }
    
    private EscalationResult executeEscalation(EscalationRule rule, Long conversationId, EscalationContext context) {
        log.info("Executing escalation rule {} for conversation {}", rule.getName(), conversationId);

        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        Long escalatedToAgentId = null;
        Long escalatedToTeamId = null;
        boolean escalatedToSupervisor = rule.getEscalateToSupervisor();
        boolean supervisorNotified = false;
        String escalationAction = rule.getEscalationAction().name();

        switch (rule.getEscalationAction()) {
            case ASSIGN_TO_AGENT:
                escalatedToAgentId = rule.getEscalateToAgentId();
                if (escalatedToAgentId != null) {
                    assignConversationToAgent(conversationId, escalatedToAgentId);
                }
                break;
            case ASSIGN_TO_TEAM:
                escalatedToTeamId = rule.getEscalateToTeamId();
                assignConversationToTeam(conversationId, escalatedToTeamId);
                break;
            case ASSIGN_TO_SUPERVISOR:
                escalatedToSupervisor = true;
                log.info("Conversation {} escalated to supervisor", conversationId);
                break;
            case MOVE_TO_QUEUE:
                moveConversationToQueue(conversationId);
                log.info("Conversation {} moved to queue", conversationId);
                break;
            case SEND_NOTIFICATION:
                sendEscalationNotification(conversationId, rule);
                log.info("Notification sent for conversation {}", conversationId);
                break;
        }

        // Notify supervisor if configured
        if (rule.getNotifySupervisor()) {
            supervisorNotified = notifySupervisor(conversationId, rule);
            log.info("Supervisor notified about escalation of conversation {}: {}", conversationId, supervisorNotified);
        }

        // Save escalation history
        saveEscalationHistory(conversationId, escalatedToAgentId, escalatedToTeamId, rule, escalatedToSupervisor, supervisorNotified, context);

        return EscalationResult.builder()
                .conversationId(conversationId)
                .escalated(true)
                .escalatedToAgentId(escalatedToAgentId)
                .escalatedToTeamId(escalatedToTeamId)
                .escalatedToSupervisor(escalatedToSupervisor)
                .escalationRuleId((Long) rule.getId())
                .escalationAction(escalationAction)
                .escalatedAt(DateUtils.nowUtcLocalDateTime())
                .reason("Escalation rule matched: " + rule.getName())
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
                log.info("Conversation {} assigned to agent {} via escalation", conversationId, agentId);
            }
        } catch (Exception e) {
            log.error("Failed to assign conversation {} to agent {}", conversationId, agentId, e);
        }
    }

    private void moveConversationToQueue(Long conversationId) {
        try {
            Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
            Conversation conversation = tenantId != null
                    ? conversationRepository.findByIdAndTenantId(conversationId, tenantId).orElse(null)
                    : null;
            if (conversation != null) {
                // Set status to QUEUED and clear agent assignment using enum
                conversation.setStatus(ConversationStatus.QUEUED);
                conversation.setAgentAssignedId(null);
                conversationRepository.save(conversation);
                log.info("Conversation {} moved to queue", conversationId);
            } else {
                log.warn("Conversation {} not found for queue move", conversationId);
            }
        } catch (Exception e) {
            log.error("Failed to move conversation {} to queue", conversationId, e);
        }
    }

    /**
     * Assign conversation to a team queue: mark it QUEUED and clear the
     * current agent so team-based routing can pick it up. The target team
     * is persisted in escalation history (escalatedToTeamId).
     */
    private void assignConversationToTeam(Long conversationId, Long teamId) {
        try {
            Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
            Conversation conversation = tenantId != null
                    ? conversationRepository.findByIdAndTenantId(conversationId, tenantId).orElse(null)
                    : null;
            if (conversation != null) {
                conversation.setStatus(ConversationStatus.QUEUED);
                conversation.setAgentAssignedId(null);
                conversationRepository.save(conversation);
                log.info("Conversation {} queued for team {} via escalation", conversationId, teamId);
            } else {
                log.warn("Conversation {} not found for team assignment", conversationId);
            }
        } catch (Exception e) {
            log.error("Failed to assign conversation {} to team {}", conversationId, teamId, e);
        }
    }

    private void sendEscalationNotification(Long conversationId, EscalationRule rule) {
        try {
            Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();

            Map<String, Object> notification = new HashMap<>();
            notification.put("type", "ESCALATION_ACTION_NOTIFICATION");
            notification.put("conversationId", conversationId);
            notification.put("ruleName", rule.getName());
            notification.put("escalationAction", rule.getEscalationAction().name());
            notification.put("priority", String.valueOf(rule.getPriority()));
            notification.put("timestamp", System.currentTimeMillis());
            notification.put("tenantId", tenantId);

            notificationWebSocketHandler.broadcastToTenant(tenantId, notification);
            log.info("Escalation notification broadcast for conversation {}", conversationId);
        } catch (Exception e) {
            log.error("Failed to send escalation notification for conversation {}: {}", conversationId, e.getMessage(), e);
        }
    }

    private boolean notifySupervisor(Long conversationId, EscalationRule rule) {
        try {
            // Get tenant ID from context
            Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
            
            // Create notification payload
            Map<String, Object> notification = new HashMap<>();
            notification.put("type", "ESCALATION_NOTIFICATION");
            notification.put("conversationId", conversationId);
            notification.put("ruleName", rule.getName());
            notification.put("triggerType", rule.getTriggerType().name());
            notification.put("escalationAction", rule.getEscalationAction().name());
            notification.put("priority", String.valueOf(rule.getPriority()));
            notification.put("timestamp", System.currentTimeMillis());
            notification.put("tenantId", tenantId);
            
            // Send notification via WebSocket to tenant
            notificationWebSocketHandler.broadcastToTenant(tenantId, notification);
            
            log.info("Supervisor notification sent for conversation {} via WebSocket", conversationId);
            return true;
        } catch (Exception e) {
            log.error("Failed to notify supervisor for conversation {}: {}", conversationId, e.getMessage(), e);
            return false;
        }
    }

    private void saveEscalationHistory(Long conversationId, Long escalatedToAgentId, Long escalatedToTeamId,
                                       EscalationRule rule, boolean escalatedToSupervisor, boolean supervisorNotified,
                                       EscalationContext context) {
        try {
            Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();

            EscalationHistory history = EscalationHistory.builder()
                    .tenantId(tenantId)
                    .conversationId(conversationId)
                    .escalatedToAgentId(escalatedToAgentId)
                    .escalatedToTeamId(escalatedToTeamId)
                    .escalationRuleId((Long) rule.getId())
                    .escalationTriggerType(rule.getTriggerType().name())
                    .escalationAction(rule.getEscalationAction().name())
                    .escalatedToSupervisor(escalatedToSupervisor)
                    .supervisorNotified(supervisorNotified)
                    .escalated(true)
                    .reason("Escalation rule matched: " + rule.getName())
                    .metadata(toJson(context.customData()))
                    .build();

            escalationHistoryRepository.save(history);
            log.info("Escalation history saved for conversation {}", conversationId);
        } catch (Exception e) {
            log.error("Failed to save escalation history for conversation {}", conversationId, e);
        }
    }
    
    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<EscalationResult> getEscalationHistory(Long conversationId) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        List<EscalationHistory> historyList = escalationHistoryRepository.findByTenantIdAndConversationId(tenantId, conversationId);

        return historyList.stream()
                .map(history -> EscalationResult.builder()
                        .conversationId(history.getConversationId())
                        .escalated(history.getEscalated())
                        .escalatedToAgentId(history.getEscalatedToAgentId())
                        .escalatedToTeamId(history.getEscalatedToTeamId())
                        .escalatedToSupervisor(history.getEscalatedToSupervisor())
                        .escalationRuleId(history.getEscalationRuleId())
                        .escalationAction(history.getEscalationAction())
                        .escalatedAt(history.getCreatedAt())
                        .reason(history.getReason())
                        .build())
                .collect(Collectors.toList());
    }

    private String toJson(Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception e) {
            log.warn("Failed to serialize escalation metadata: {}", e.getMessage());
            return null;
        }
    }
}
