package com.chatbot.core.message.store.service;

import com.chatbot.core.message.store.dto.AgentConversationStatsResponse;
import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.mapper.AgentConversationStatsMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

/**
 * Service for calculating agent conversation statistics
 * Provides KPI metrics and chart data for individual agent performance
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AgentConversationStatsService {

    private final ConversationRepository conversationRepository;
    private final AgentRepository agentRepository;
    private final AgentConversationStatsMapper agentConversationStatsMapper;

    /**
     * Get conversation statistics for a specific agent within a period
     */
    public AgentConversationStatsResponse getAgentStats(Long agentId, Long tenantId, String period) {
        log.info("Getting stats for agent {} in tenant {} for period {}", agentId, tenantId, period);
        
        // Calculate period start date
        LocalDateTime since = calculatePeriodStart(period);
        
        // Get agent info (tenant-scoped)
        Agent agent = agentRepository.findByIdAndTenantId(agentId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Agent not found: " + agentId));
        
        // Calculate KPI metrics
        Long totalConversations = conversationRepository.countByAgentAndPeriod(tenantId, agentId, since);
        Long resolvedCount = conversationRepository.countByAgentAndStatusAndPeriod(tenantId, agentId, "resolved", since);
        Long unresolvedCount = conversationRepository.countByAgentAndStatusAndPeriod(tenantId, agentId, "unresolved", since);
        Long pendingCount = conversationRepository.countByAgentAndStatusAndPeriod(tenantId, agentId, "pending", since);
        
        Double resolutionRate = totalConversations > 0 ? (resolvedCount * 100.0 / totalConversations) : 0.0;
        Double avgFirstResponseSeconds = conversationRepository.getAvgFirstResponseSecondsByAgent(tenantId, agentId, since);
        Double csatScore = conversationRepository.getAvgCsatByAgentAndPeriod(tenantId, agentId, since);
        Long slaBreachCount = conversationRepository.sumSlaBreachesByAgent(tenantId, agentId, since);
        
        // Get daily stats for chart
        List<Object[]> dailyStatsRaw = conversationRepository.getDailyStatsByAgent(tenantId, agentId, since);
        List<AgentConversationStatsResponse.DailyStatPoint> dailyStats = dailyStatsRaw.stream()
                .map(agentConversationStatsMapper::toDailyStatPoint)
                .collect(Collectors.toList());
        
        return agentConversationStatsMapper.toResponse(
                agentId, agent, period,
                totalConversations, resolvedCount, unresolvedCount, pendingCount,
                resolutionRate, avgFirstResponseSeconds, csatScore, slaBreachCount,
                dailyStats
        );
    }

    /**
     * Get leaderboard for all agents within a period
     * Sorted by resolvedCount DESC
     */
    public List<AgentConversationStatsResponse> getLeaderboard(Long tenantId, String period) {
        log.info("Getting leaderboard for tenant {} for period {}", tenantId, period);
        
        // Calculate period start date
        LocalDateTime since = calculatePeriodStart(period);
        
        // Get all agents for tenant
        List<Agent> agents = agentRepository.findByTenantId(tenantId);
        
        // Calculate stats for each agent
        List<AgentConversationStatsResponse> leaderboard = agents.stream()
                .map(agent -> getAgentStats(agent.getId(), tenantId, period))
                .sorted((a, b) -> Long.compare(b.resolvedCount(), a.resolvedCount())) // Sort by resolvedCount DESC
                .collect(Collectors.toList());
        
        return leaderboard;
    }

    /**
     * Calculate period start date based on period string
     */
    private LocalDateTime calculatePeriodStart(String period) {
        LocalDateTime now = DateUtils.nowUtcLocalDateTime();
        switch (period) {
            case "7d":
                return now.minusDays(7);
            case "30d":
                return now.minusDays(30);
            case "90d":
                return now.minusDays(90);
            default:
                return now.minusDays(7); // Default to 7 days
        }
    }
}
