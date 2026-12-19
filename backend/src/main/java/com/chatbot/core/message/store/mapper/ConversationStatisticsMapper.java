package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.ActivityResponse;
import com.chatbot.core.message.store.dto.ChartDataPointResponse;
import com.chatbot.core.message.store.dto.ConversationStatisticsResponse;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
public class ConversationStatisticsMapper {

    public ConversationStatisticsResponse toStatisticsResponse(
            Long totalConversations,
            Long activeTakeovers,
            Long pendingMessages,
            Long todayMessages,
            Double growthRate,
            Long activeUsers,
            Double userGrowth,
            Long botResponses,
            Double responseRate,
            Long activeConnections,
            Long averageResponseTime,
            Long totalMessages,
            Double satisfactionRate
    ) {
        return new ConversationStatisticsResponse(
                totalConversations,
                activeTakeovers,
                pendingMessages,
                todayMessages,
                growthRate,
                activeUsers,
                userGrowth,
                botResponses,
                responseRate,
                activeConnections,
                averageResponseTime,
                totalMessages,
                satisfactionRate
        );
    }

    public ConversationStatisticsResponse toEmptyStatisticsResponse() {
        return toStatisticsResponse(
                0L, 0L, 0L, 0L, 0.0, 0L, 0.0, 0L, 0.0, 0L, null, 0L, null
        );
    }

    public ChartDataPointResponse toDailyChartResponse(Object[] result, String dateFormat) {
        Timestamp date = (Timestamp) result[0];
        long count = ((Number) result[1]).longValue();
        return new ChartDataPointResponse(
                date.toLocalDateTime().format(DateTimeFormatter.ofPattern(dateFormat)),
                count,
                date.toLocalDateTime().toString()
        );
    }

    public ChartDataPointResponse toWeeklyChartResponse(Object[] result, int weekNumber) {
        Timestamp date = (Timestamp) result[0];
        long count = ((Number) result[1]).longValue();
        return new ChartDataPointResponse(
                "Week " + weekNumber,
                count,
                date.toLocalDateTime().toString()
        );
    }

    public ChartDataPointResponse toMonthlyChartResponse(Object[] result) {
        Timestamp date = (Timestamp) result[0];
        long count = ((Number) result[1]).longValue();
        return new ChartDataPointResponse(
                date.toLocalDateTime().format(DateTimeFormatter.ofPattern("MMM")),
                count,
                date.toLocalDateTime().toString()
        );
    }

    public ChartDataPointResponse toQuarterlyChartResponse(LocalDate current, int quarterNumber, long count) {
        return new ChartDataPointResponse(
                "Q" + quarterNumber,
                count,
                current.toString()
        );
    }

    public ActivityResponse toActivityResponse(Conversation conversation) {
        String userName = conversation.getUserName() != null && !conversation.getUserName().isBlank()
                ? conversation.getUserName()
                : "User " + conversation.getExternalUserId();

        String type;
        String title;
        String description;
        if (Boolean.TRUE.equals(conversation.getIsTakenOverByAgent())) {
            type = "takeover";
            title = "Agent took over conversation";
            description = "Agent assumed control of conversation with " + userName;
        } else if (Boolean.TRUE.equals(conversation.getIsClosedByAgent())) {
            type = "closed";
            title = "Conversation closed";
            description = "Conversation with " + userName + " was closed";
        } else if (ConversationStatus.OPEN.equals(conversation.getStatus())) {
            type = "conversation";
            title = "New conversation started";
            description = userName + " started a new chat via " +
                    (conversation.getChannel() != null ? conversation.getChannel().name() : "Unknown");
        } else {
            type = "bot_response";
            title = "Bot responded";
            description = "Bot replied to " + userName;
        }

        return new ActivityResponse(
                "conv_" + conversation.getId(),
                type,
                title,
                description,
                conversation.getUpdatedAt()
        );
    }
}
