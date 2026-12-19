package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.AgentConversationStatsResponse;
import com.chatbot.core.message.store.model.Agent;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AgentConversationStatsMapper {

    public AgentConversationStatsResponse.DailyStatPoint toDailyStatPoint(Object[] row) {
        return new AgentConversationStatsResponse.DailyStatPoint(
                ((java.sql.Date) row[0]).toString(),
                ((Number) row[1]).longValue(),
                ((Number) row[2]).longValue()
        );
    }

    public AgentConversationStatsResponse toResponse(
            Long agentId,
            Agent agent,
            String period,
            Long totalConversations,
            Long resolvedCount,
            Long unresolvedCount,
            Long pendingCount,
            Double resolutionRate,
            Double avgFirstResponseSeconds,
            Double csatScore,
            Long slaBreachCount,
            List<AgentConversationStatsResponse.DailyStatPoint> dailyStats
    ) {
        return new AgentConversationStatsResponse(
                agentId,
                agent.getName(),
                period,
                totalConversations,
                resolvedCount,
                unresolvedCount,
                pendingCount,
                resolutionRate,
                avgFirstResponseSeconds,
                csatScore,
                slaBreachCount,
                agent.getCurrentLoad(),
                dailyStats
        );
    }
}
