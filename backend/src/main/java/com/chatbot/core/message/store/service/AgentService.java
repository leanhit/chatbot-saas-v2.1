package com.chatbot.core.message.store.service;

import com.chatbot.core.message.store.dto.AgentRequest;
import com.chatbot.core.message.store.dto.AgentResponse;
import com.chatbot.core.message.store.mapper.AgentMapper;
import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

/**
 * Service for managing agents
 * Implements Phase 3.1: Agent Management System
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AgentService {

    private final AgentRepository agentRepository;
    private final AgentMapper agentMapper;
    private final com.chatbot.core.training.service.OnboardingService onboardingService;
    private final TenantAuditLogService auditLogService;
    private final TenantPermissionValidator permissionValidator;

    private String currentUserEmail() {
        try {
            return permissionValidator.getCurrentUserEmail();
        } catch (Exception e) {
            return "system";
        }
    }

    // Email validation pattern
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    /**
     * Validate agent data
     */
    private void validateAgent(Agent agent) {
        if (agent.getName() == null || agent.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Agent name cannot be empty");
        }
        
        if (agent.getEmail() == null || agent.getEmail().trim().isEmpty()) {
            throw new IllegalArgumentException("Agent email cannot be empty");
        }
        
        if (!EMAIL_PATTERN.matcher(agent.getEmail()).matches()) {
            throw new IllegalArgumentException("Invalid email format: " + agent.getEmail());
        }
        
        if (agent.getRole() == null) {
            throw new IllegalArgumentException("Agent role cannot be null");
        }
        
        if (agent.getMaxConcurrentConversations() == null || agent.getMaxConcurrentConversations() <= 0) {
            throw new IllegalArgumentException("Max concurrent conversations must be greater than 0");
        }
        
        if (agent.getCurrentLoad() == null || agent.getCurrentLoad() < 0) {
            throw new IllegalArgumentException("Current load cannot be negative");
        }
        
        if (agent.getCurrentLoad() > agent.getMaxConcurrentConversations()) {
            throw new IllegalArgumentException("Current load cannot exceed max concurrent conversations");
        }
        
        if (agent.getTenantId() == null) {
            throw new IllegalArgumentException("Tenant ID cannot be null");
        }
    }

    /**
     * Create a new agent
     */
    @Transactional("messageTransactionManager")
    public Agent createAgent(Agent agent) {
        validateAgent(agent);
        
        agent.setCreatedAt(DateUtils.nowUtcLocalDateTime());
        agent.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        agent.setLastActivityAt(DateUtils.nowUtcLocalDateTime());
        
        Agent savedAgent = agentRepository.save(agent);
        log.info("Created new agent: {} for tenant {}", savedAgent.getEmail(), savedAgent.getTenantId());
        auditLogService.logActionAsync(savedAgent.getTenantId(), currentUserEmail(),
                "AGENT_CREATED", "agentId=" + savedAgent.getId() + ", email=" + savedAgent.getEmail());

        return savedAgent;
    }

    /**
     * Update an existing agent
     */
    @Transactional("messageTransactionManager")
    public Agent updateAgent(Long agentId, Agent updatedAgent) {
        validateAgent(updatedAgent);
        
        return agentRepository.findById(agentId)
            .map(existingAgent -> {
                existingAgent.setName(updatedAgent.getName());
                existingAgent.setEmail(updatedAgent.getEmail());
                existingAgent.setRole(updatedAgent.getRole());
                existingAgent.setStatus(updatedAgent.getStatus());
                existingAgent.setSkills(updatedAgent.getSkills());
                existingAgent.setAssignmentPreferences(updatedAgent.getAssignmentPreferences());
                existingAgent.setActive(updatedAgent.getActive());
                existingAgent.setBio(updatedAgent.getBio());
                existingAgent.setPhoneNumber(updatedAgent.getPhoneNumber());
                existingAgent.setAvatarUrl(updatedAgent.getAvatarUrl());
                existingAgent.setMaxConcurrentConversations(updatedAgent.getMaxConcurrentConversations());
                existingAgent.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
                
                return agentRepository.save(existingAgent);
            })
            .orElseThrow(() -> new ResourceNotFoundException("Agent not found: " + agentId));
    }

    /**
     * Update an existing agent — validates that the agent belongs to the given tenant.
     * Use this overload from HTTP endpoints to prevent cross-tenant manipulation.
     */
    @Transactional("messageTransactionManager")
    public Agent updateAgent(Long agentId, Agent updatedAgent, Long tenantId) {
        if (tenantId == null) {
            throw new IllegalArgumentException("Tenant ID cannot be null");
        }
        Agent existing = agentRepository.findByIdAndTenantId(agentId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Agent " + agentId + " does not belong to tenant " + tenantId));
        updatedAgent.setTenantId(tenantId);
        if (updatedAgent.getCurrentLoad() == null) {
            updatedAgent.setCurrentLoad(existing.getCurrentLoad());
        }
        validateAgent(updatedAgent);
        existing.setName(updatedAgent.getName());
        existing.setEmail(updatedAgent.getEmail());
        existing.setRole(updatedAgent.getRole());
        existing.setStatus(updatedAgent.getStatus());
        existing.setSkills(updatedAgent.getSkills());
        existing.setAssignmentPreferences(updatedAgent.getAssignmentPreferences());
        existing.setActive(updatedAgent.getActive());
        existing.setBio(updatedAgent.getBio());
        existing.setPhoneNumber(updatedAgent.getPhoneNumber());
        existing.setAvatarUrl(updatedAgent.getAvatarUrl());
        existing.setMaxConcurrentConversations(updatedAgent.getMaxConcurrentConversations());
        existing.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        Agent saved = agentRepository.save(existing);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "AGENT_UPDATED", "agentId=" + agentId);
        return saved;
    }

    /**
     * Update agent using DTO — validates that the agent belongs to the given tenant.
     * Converts DTO to entity, validates, and returns response DTO.
     */
    @Transactional("messageTransactionManager")
    public AgentResponse updateAgentFromDto(Long agentId, AgentRequest requestDto, Long tenantId) {
        // Convert DTO to entity
        Agent updatedAgent = convertDTOToEntity(requestDto);
        
        // Update using existing method with tenant validation
        Agent updated = updateAgent(agentId, updatedAgent, tenantId);
        
        // Convert back to response DTO
        return agentMapper.toResponse(updated);
    }

    /**
     * Convert AgentRequest to Agent entity
     */
    private Agent convertDTOToEntity(AgentRequest dto) {
        Agent agent = new Agent();
        agent.setName(dto.name());
        agent.setEmail(dto.email());
        
        // Convert role string to enum
        if (dto.role() != null) {
            try {
                agent.setRole(Agent.AgentRole.valueOf(dto.role()));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid agent role: " + dto.role());
            }
        }
        
        // Convert status string to enum
        if (dto.status() != null) {
            try {
                agent.setStatus(Agent.AgentStatus.valueOf(dto.status()));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid agent status: " + dto.status());
            }
        }
        
        agent.setCurrentLoad(dto.currentLoad());
        agent.setMaxConcurrentConversations(dto.maxConcurrentConversations());
        agent.setSkills(dto.skills());
        agent.setAssignmentPreferences(dto.assignmentPreferences());
        agent.setActive(dto.active());
        agent.setBio(dto.bio());
        agent.setPhoneNumber(dto.phoneNumber());
        agent.setAvatarUrl(dto.avatarUrl());
        
        return agent;
    }

    /**
     * Get all agents as response DTOs for a tenant
     */
    public List<AgentResponse> getAgentDTOsByTenant(Long tenantId) {
        return agentRepository.findByTenantId(tenantId).stream()
                .map(agentMapper::toResponse)
                .collect(Collectors.toList());
    }

    /**
     * Get active agents as response DTOs for a tenant
     */
    public List<AgentResponse> getActiveAgentDTOsByTenant(Long tenantId) {
        return agentRepository.findByTenantIdAndActiveOrderByCreatedAtDesc(tenantId, true).stream()
                .map(agentMapper::toResponse)
                .collect(Collectors.toList());
    }

    /**
     * Get available agents as response DTOs for a tenant
     */
    public List<AgentResponse> getAvailableAgentDTOs(Long tenantId) {
        return agentRepository.findAvailableAgentsByTenantId(tenantId).stream()
                .map(agentMapper::toResponse)
                .collect(Collectors.toList());
    }

    /**
     * Get agent by ID as response DTO
     */
    public Optional<AgentResponse> getAgentDTOById(Long agentId) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId != null) {
            return agentRepository.findByIdAndTenantId(agentId, tenantId)
                    .map(agentMapper::toResponse);
        }
        return agentRepository.findById(agentId)
                .map(agentMapper::toResponse);
    }

    /**
     * Delete an agent
     */
    @Transactional("messageTransactionManager")
    public void deleteAgent(Long agentId) {
        if (!agentRepository.existsById(agentId)) {
            throw new ResourceNotFoundException("Agent not found: " + agentId);
        }
        agentRepository.deleteById(agentId);
        log.info("Deleted agent: {}", agentId);
    }

    /**
     * Delete an agent — validates that the agent belongs to the given tenant.
     * Use this overload from HTTP endpoints to prevent cross-tenant manipulation.
     */
    @Transactional("messageTransactionManager")
    public void deleteAgent(Long agentId, Long tenantId) {
        if (tenantId == null) {
            throw new IllegalArgumentException("Tenant ID cannot be null");
        }
        Agent agent = agentRepository.findByIdAndTenantId(agentId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Agent " + agentId + " does not belong to tenant " + tenantId));
        agentRepository.delete(agent);
        log.info("Deleted agent: {} from tenant: {}", agentId, tenantId);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "AGENT_DELETED", "agentId=" + agentId);
    }

    /**
     * Get agent by ID
     */
    public Optional<Agent> getAgentById(Long agentId) {
        return agentRepository.findById(agentId);
    }

    /**
     * Get agent by ID scoped to tenant
     */
    public Optional<Agent> getAgentByIdAndTenantId(Long agentId, Long tenantId) {
        if (tenantId == null) {
            return Optional.empty();
        }
        return agentRepository.findByIdAndTenantId(agentId, tenantId);
    }

    /**
     * Get agent by user ID and tenant ID (tenant-scoped for security)
     * Use this method instead of getAgentByUserId to prevent cross-tenant data leakage
     */
    public Optional<Agent> getAgentByUserIdAndTenantId(Long userId, Long tenantId) {
        return agentRepository.findByUserIdAndTenantId(userId, tenantId);
    }

    /**
     * Get agent by user ID (DEPRECATED - use getAgentByUserIdAndTenantId instead)
     * This method is not tenant-scoped and may return agents from wrong tenants
     */
    @Deprecated
    public Optional<Agent> getAgentByUserId(Long userId) {
        return agentRepository.findByUserId(userId);
    }

    /**
     * Get all agents for a tenant
     */
    public List<Agent> getAgentsByTenant(Long tenantId) {
        return agentRepository.findByTenantId(tenantId);
    }

    /**
     * Get active agents for a tenant
     */
    public List<Agent> getActiveAgentsByTenant(Long tenantId) {
        return agentRepository.findByTenantIdAndActiveOrderByCreatedAtDesc(tenantId, true);
    }

    /**
     * Get available agents (online and can accept more conversations)
     */
    public List<Agent> getAvailableAgents(Long tenantId) {
        return agentRepository.findAvailableAgentsByTenantId(tenantId);
    }

    /**
     * Get agents by status
     */
    public List<Agent> getAgentsByStatus(Long tenantId, Agent.AgentStatus status) {
        return agentRepository.findByTenantIdAndStatus(tenantId, status);
    }

    /**
     * Get agents by role
     */
    public List<Agent> getAgentsByRole(Long tenantId, Agent.AgentRole role) {
        return agentRepository.findByTenantIdAndRole(tenantId, role);
    }

    /**
     * Get agents by skill
     * Uses database-level JSON query to avoid N+1 problem
     */
    public List<Agent> getAgentsBySkill(Long tenantId, String skill) {
        return agentRepository.findAgentsBySkill(tenantId, skill);
    }

    /**
     * Update agent status
     */
    @Transactional("messageTransactionManager")
    public void updateAgentStatus(Long agentId, Agent.AgentStatus status) {
        // Phase 3: onboarding must be complete before agent goes ONLINE
        if (status == Agent.AgentStatus.ONLINE) {
            assertOnboardingComplete(agentId);
        }
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        var agentOpt = tenantId != null
                ? agentRepository.findByIdAndTenantId(agentId, tenantId)
                : agentRepository.findById(agentId);
        agentOpt.ifPresent(agent -> {
            agent.setStatus(status);
            agent.setLastActivityAt(DateUtils.nowUtcLocalDateTime());
            agent.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
            agentRepository.save(agent);
            
            log.info("Updated agent {} status to {}", agentId, status);
        });
    }

    /**
     * Phase 3 rule: agent cannot go ONLINE until required onboarding tasks are completed.
     */
    private void assertOnboardingComplete(Long agentId) {
        try {
            Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
            if (tenantId == null) {
                return; // no tenant context (e.g. system job) — skip gate
            }
            if (!onboardingService.isOnboardingComplete(agentId, tenantId)) {
                throw new IllegalStateException(
                    "Agent " + agentId + " cannot go ONLINE: onboarding tasks not completed");
            }
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[Onboarding] Could not verify onboarding status for agent {}: {}", agentId, e.getMessage());
        }
    }

    /**
     * Update agent availability (set online/offline)
     */
    public void setAgentOnline(Long agentId) {
        updateAgentStatus(agentId, Agent.AgentStatus.ONLINE);
    }

    public void setAgentOffline(Long agentId) {
        updateAgentStatus(agentId, Agent.AgentStatus.OFFLINE);
    }

    public void setAgentAway(Long agentId) {
        updateAgentStatus(agentId, Agent.AgentStatus.AWAY);
    }

    public void setAgentBusy(Long agentId) {
        updateAgentStatus(agentId, Agent.AgentStatus.BUSY);
    }

    /**
     * Increment agent load (when assigned a new conversation)
     */
    @Transactional("messageTransactionManager")
    public void incrementAgentLoad(Long agentId) {
        findScopedAgent(agentId).ifPresent(agent -> {
            agent.incrementLoad();
            agent.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
            agentRepository.save(agent);
            
            log.info("Incremented load for agent {}. Current load: {}", agentId, agent.getCurrentLoad());
        });
    }

    /**
     * Decrement agent load (when conversation is released/closed)
     */
    @Transactional("messageTransactionManager")
    public void decrementAgentLoad(Long agentId) {
        findScopedAgent(agentId).ifPresent(agent -> {
            agent.decrementLoad();
            agent.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
            agentRepository.save(agent);
            
            log.info("Decremented load for agent {}. Current load: {}", agentId, agent.getCurrentLoad());
        });
    }

    /**
     * Update agent last activity
     */
    @Transactional("messageTransactionManager")
    public void updateLastActivity(Long agentId) {
        findScopedAgent(agentId).ifPresent(agent -> {
            agent.setLastActivityAt(DateUtils.nowUtcLocalDateTime());
            agentRepository.save(agent);
        });
    }

    private Optional<Agent> findScopedAgent(Long agentId) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        return tenantId != null
                ? agentRepository.findByIdAndTenantId(agentId, tenantId)
                : agentRepository.findById(agentId);
    }

    /**
     * Get agent statistics for a tenant
     */
    public AgentStats getAgentStats(Long tenantId) {
        long totalAgents = agentRepository.countByTenantId(tenantId);
        long activeAgents = agentRepository.countByTenantIdAndActive(tenantId, true);
        long onlineAgents = agentRepository.countByTenantIdAndStatus(tenantId, Agent.AgentStatus.ONLINE);
        
        List<Agent> allAgents = agentRepository.findByTenantId(tenantId);
        int totalLoad = allAgents.stream().mapToInt(Agent::getCurrentLoad).sum();
        int maxCapacity = allAgents.stream().mapToInt(Agent::getMaxConcurrentConversations).sum();
        
        return AgentStats.builder()
            .totalAgents(totalAgents)
            .activeAgents(activeAgents)
            .onlineAgents(onlineAgents)
            .totalLoad(totalLoad)
            .maxCapacity(maxCapacity)
            .utilization(maxCapacity > 0 ? (double) totalLoad / maxCapacity * 100 : 0)
            .build();
    }

    /**
     * Find best available agent for conversation assignment
     * Considers load balancing and skills
     */
    public Optional<Agent> findBestAgentForAssignment(Long tenantId, List<String> requiredSkills) {
        List<Agent> availableAgents = getAvailableAgents(tenantId);
        
        if (availableAgents.isEmpty()) {
            return Optional.empty();
        }
        
        // If no specific skills required, return agent with lowest load
        if (requiredSkills == null || requiredSkills.isEmpty()) {
            return availableAgents.stream()
                .min((a1, a2) -> Integer.compare(a1.getCurrentLoad(), a2.getCurrentLoad()));
        }
        
        // Find agents with required skills
        List<Agent> skilledAgents = availableAgents.stream()
            .filter(agent -> agent.getSkills() != null && agent.getSkills().containsAll(requiredSkills))
            .toList();
        
        if (skilledAgents.isEmpty()) {
            // No agents with required skills, return any available agent with lowest load
            return availableAgents.stream()
                .min((a1, a2) -> Integer.compare(a1.getCurrentLoad(), a2.getCurrentLoad()));
        }
        
        // Return skilled agent with lowest load
        return skilledAgents.stream()
            .min((a1, a2) -> Integer.compare(a1.getCurrentLoad(), a2.getCurrentLoad()));
    }

    /**
     * Agent statistics DTO
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class AgentStats {
        private long totalAgents;
        private long activeAgents;
        private long onlineAgents;
        private int totalLoad;
        private int maxCapacity;
        private double utilization; // percentage
    }
}
