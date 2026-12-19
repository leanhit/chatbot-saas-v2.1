package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.ActivityResponse;
import com.chatbot.core.message.store.dto.ChartDataPointResponse;
import com.chatbot.core.message.store.dto.ConversationStatisticsResponse;
import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConversationStatisticsMapperTest {

    private final ConversationStatisticsMapper mapper = new ConversationStatisticsMapper();

    @Test
    void mapsStatisticsAndEmptyFallback() {
        ConversationStatisticsResponse response = mapper.toStatisticsResponse(
                100L, 5L, 50L, 20L, 20.0, 15L, 10.0, 800L, 80.0, 3L, null, 1000L, null
        );
        assertEquals(100L, response.totalConversations());
        assertEquals(50L, response.pendingMessages());
        assertEquals(80.0, response.responseRate());

        ConversationStatisticsResponse empty = mapper.toEmptyStatisticsResponse();
        assertEquals(0L, empty.totalConversations());
        assertEquals(0L, empty.totalMessages());
    }

    @Test
    void mapsChartAndActivityContracts() {
        Timestamp timestamp = Timestamp.valueOf(LocalDateTime.of(2025, 1, 2, 3, 4, 5));
        ChartDataPointResponse daily = mapper.toDailyChartResponse(
                new Object[]{timestamp, 12L}, "EEE"
        );
        assertEquals("Thu", daily.label());
        assertEquals(12L, daily.value());

        ChartDataPointResponse quarterly = mapper.toQuarterlyChartResponse(
                java.time.LocalDate.of(2025, 1, 1), 1, 25L
        );
        assertEquals("Q1", quarterly.label());
        assertEquals(25L, quarterly.value());

        LocalDateTime updatedAt = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        Conversation takeover = Conversation.builder()
                .id(12L)
                .userName("Customer")
                .isTakenOverByAgent(true)
                .build();
        takeover.setUpdatedAt(updatedAt);
        ActivityResponse takeoverActivity = mapper.toActivityResponse(takeover);
        assertEquals("conv_12", takeoverActivity.id());
        assertEquals("takeover", takeoverActivity.type());
        assertEquals(updatedAt, takeoverActivity.timestamp());

        Conversation open = Conversation.builder()
                .id(13L)
                .externalUserId("visitor-1")
                .status(ConversationStatus.OPEN)
                .channel(Channel.WEB)
                .build();
        ActivityResponse openActivity = mapper.toActivityResponse(open);
        assertEquals("New conversation started", openActivity.title());
        assertEquals("User visitor-1 started a new chat via WEB", openActivity.description());
    }
}
