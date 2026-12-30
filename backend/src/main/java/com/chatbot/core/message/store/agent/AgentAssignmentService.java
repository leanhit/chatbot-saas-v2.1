package com.chatbot.core.message.store.agent;

import com.chatbot.core.message.store.takeover.exception.ConversationNotFoundException;
import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.service.ConversationEventService;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Service for skills-based agent assignment
 * Implements Phase 3.2: Skills-based Routing
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AgentAssignmentService {

    private final AgentRepository agentRepository;
    private final ConversationRepository conversationRepository;
    private final AgentService agentService;
    private final ObjectMapper objectMapper;
    private final ConversationEventService conversationEventService;

    /**
     * Assign conversation to best matching agent based on skills
     * @param conversation The conversation to assign
     * @param requiredSkills List of required skills for this conversation
     * @return The assigned agent, or empty if no suitable agent found
     */
    public Optional<Agent> assignConversationToAgent(Conversation conversation, List<String> requiredSkills) {
        Long tenantId = conversation.getTenantId();

        // Get all available agents
        List<Agent> availableAgents = agentRepository.findAvailableAgentsByTenantId(tenantId);

        if (availableAgents.isEmpty()) {
            log.warn("No available agents for tenant {}", tenantId);
            return Optional.empty();
        }

        // Filter only ONLINE agents
        List<Agent> onlineAgents = filterOnlineAgents(availableAgents);
        if (onlineAgents.isEmpty()) {
            log.warn("No online agents for tenant {}. All agents are offline.", tenantId);
            return Optional.empty();
        }

        // If no specific skills required, use load balancing
        if (requiredSkills == null || requiredSkills.isEmpty()) {
            return assignByLoadBalancing(onlineAgents);
        }

        // Filter agents with required skills
        List<Agent> skilledAgents = filterAgentsBySkills(onlineAgents, requiredSkills);

        if (skilledAgents.isEmpty()) {
            log.warn("No online agents with required skills: {}. Using load balancing fallback.", requiredSkills);
            return assignByLoadBalancing(onlineAgents);
        }

        // Assign based on skill match score and load
        return assignBySkillMatchAndLoad(skilledAgents, requiredSkills);
    }

    /**
     * Filter agents by required skills
     */
    private List<Agent> filterAgentsBySkills(List<Agent> agents, List<String> requiredSkills) {
        return agents.stream()
            .filter(agent -> agent.getSkills() != null && agent.getSkills().containsAll(requiredSkills))
            .collect(Collectors.toList());
    }

    /**
     * Filter agents by online status
     */
    private List<Agent> filterOnlineAgents(List<Agent> agents) {
        return agents.stream()
            .filter(agent -> agent.getStatus() == Agent.AgentStatus.ONLINE)
            .collect(Collectors.toList());
    }

    /**
     * Assign by load balancing (lowest load first)
     */
    private Optional<Agent> assignByLoadBalancing(List<Agent> agents) {
        return agents.stream()
            .min(Comparator.comparingInt(Agent::getCurrentLoad));
    }

    /**
     * Assign by skill match score and load
     * Considers both skill match quality and current load
     */
    private Optional<Agent> assignBySkillMatchAndLoad(List<Agent> agents, List<String> requiredSkills) {
        return agents.stream()
            .min((a1, a2) -> {
                // Calculate score for each agent
                double score1 = calculateAssignmentScore(a1, requiredSkills);
                double score2 = calculateAssignmentScore(a2, requiredSkills);
                
                // Higher score is better, but we want min for this comparison
                // So we invert the scores
                return Double.compare(score2, score1);
            });
    }

    /**
     * Calculate assignment score for an agent
     * Higher score means better match
     */
    private double calculateAssignmentScore(Agent agent, List<String> requiredSkills) {
        double score = 0;

        // Skill match bonus
        if (agent.getSkills() != null) {
            int matchedSkills = 0;
            for (String skill : requiredSkills) {
                if (agent.getSkills().contains(skill)) {
                    matchedSkills++;
                }
            }
            score += matchedSkills * 10; // Each matched skill gives 10 points
        }

        // Load penalty (lower load is better)
        double loadRatio = (double) agent.getCurrentLoad() / agent.getMaxConcurrentConversations();
        score -= loadRatio * 5; // Penalty based on load ratio

        return score;
    }

    /**
     * Auto-assign conversation based on conversation attributes
     * Uses conversation language, customer tier, and custom attributes to determine required skills
     */
    public Optional<Agent> autoAssignConversation(Conversation conversation) {
        List<String> requiredSkills = new ArrayList<>();

        // Add language skill if specified
        if (conversation.getLanguage() != null) {
            requiredSkills.add(conversation.getLanguage().toLowerCase());
        }

        // Add customer tier skill
        if (conversation.getCustomerTier() != null) {
            requiredSkills.add(conversation.getCustomerTier().toLowerCase());
        }

        // Parse custom attributes for additional skill requirements
        if (conversation.getCustomAttributes() != null) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> attributes = objectMapper.readValue(
                    conversation.getCustomAttributes(),
                    Map.class
                );
                
                if (attributes.containsKey("requiredSkills")) {
                    Object skillsObj = attributes.get("requiredSkills");
                    if (skillsObj instanceof List) {
                        @SuppressWarnings("unchecked")
                        List<String> skillsList = (List<String>) skillsObj;
                        requiredSkills.addAll(skillsList);
                    }
                }
            } catch (Exception e) {
                log.error("Failed to parse custom attributes for skill matching", e);
            }
        }

        return assignConversationToAgent(conversation, requiredSkills);
    }

    /**
     * Reassign conversation to different agent
     */
    public boolean reassignConversation(Long conversationId, Long newAgentId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new ConversationNotFoundException("Tenant context missing");
        }
        Conversation conversation = conversationRepository.findByIdAndTenantId(conversationId, tenantId)
            .orElseThrow(() -> new ConversationNotFoundException("Conversation not found for reassignment: " + conversationId));

        Agent newAgent = agentRepository.findByIdAndTenantId(newAgentId, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Agent not found for reassignment: " + newAgentId));

        if (newAgent.getTenantId() == null || !newAgent.getTenantId().equals(conversation.getTenantId())) {
            throw new ResourceNotFoundException("Agent not found for reassignment: " + newAgentId);
        }

        // Check if new agent can accept more conversations
        if (!newAgent.canAcceptMoreConversations()) {
            log.warn("Agent {} cannot accept more conversations", newAgentId);
            return false;
        }

        // Decrement load from old agent if assigned
        if (conversation.getAgentAssignedId() != null) {
            agentService.decrementAgentLoad(conversation.getAgentAssignedId());
        }

        // Assign to new agent
        conversation.setAgentAssignedId(newAgentId);
        conversation.setIsTakenOverByAgent(true);
        conversationRepository.save(conversation);
        conversationEventService.record(conversationId, ConversationEventService.CONVERSATION_REASSIGNED,
                ConversationEventService.ACTOR_SYSTEM, String.valueOf(newAgentId), null, null, null);

        // Increment load for new agent
        agentService.incrementAgentLoad(newAgentId);

        log.info("Reassigned conversation {} to agent {}", conversationId, newAgentId);
        return true;
    }

    /**
     * Get recommended agents for a conversation
     * Returns list of agents sorted by match score (best first)
     */
    public List<Agent> getRecommendedAgents(Conversation conversation, List<String> requiredSkills, int limit) {
        Long tenantId = conversation.getTenantId();
        List<Agent> availableAgents = agentRepository.findAvailableAgentsByTenantId(tenantId);

        if (availableAgents.isEmpty()) {
            return Collections.emptyList();
        }

        // Filter only ONLINE agents
        List<Agent> onlineAgents = filterOnlineAgents(availableAgents);
        if (onlineAgents.isEmpty()) {
            log.warn("No online agents for tenant {} in getRecommendedAgents", tenantId);
            return Collections.emptyList();
        }

        // If no skills required, return by load
        if (requiredSkills == null || requiredSkills.isEmpty()) {
            return onlineAgents.stream()
                .sorted(Comparator.comparingInt(Agent::getCurrentLoad))
                .limit(limit)
                .collect(Collectors.toList());
        }

        // Sort by assignment score
        return onlineAgents.stream()
            .sorted((a1, a2) -> {
                double score1 = calculateAssignmentScore(a1, requiredSkills);
                double score2 = calculateAssignmentScore(a2, requiredSkills);
                return Double.compare(score2, score1); // Descending order
            })
            .limit(limit)
            .collect(Collectors.toList());
    }

    /**
     * Check if agent has specific skill
     */
    public boolean agentHasSkill(Long agentId, String skill) {
        return agentRepository.findById(agentId)
            .map(agent -> agent.getSkills() != null && agent.getSkills().contains(skill))
            .orElse(false);
    }

    /**
     * Add skill to agent
     */
    public void addSkillToAgent(Long agentId, String skill) {
        agentRepository.findById(agentId).ifPresent(agent -> {
            if (agent.getSkills() == null) {
                agent.setSkills(new HashSet<>());
            }
            agent.getSkills().add(skill);
            agentRepository.save(agent);
            log.info("Added skill {} to agent {}", skill, agentId);
        });
    }

    /**
     * Remove skill from agent
     */
    public void removeSkillFromAgent(Long agentId, String skill) {
        agentRepository.findById(agentId).ifPresent(agent -> {
            if (agent.getSkills() != null) {
                agent.getSkills().remove(skill);
                agentRepository.save(agent);
                log.info("Removed skill {} from agent {}", skill, agentId);
            }
        });
    }

    /**
     * Get skill distribution across agents
     */
    public Map<String, Integer> getSkillDistribution(Long tenantId) {
        List<Agent> agents = agentRepository.findByTenantId(tenantId);
        Map<String, Integer> distribution = new HashMap<>();

        for (Agent agent : agents) {
            if (agent.getSkills() != null) {
                for (String skill : agent.getSkills()) {
                    distribution.put(skill, distribution.getOrDefault(skill, 0) + 1);
                }
            }
        }

        return distribution;
    }
}
