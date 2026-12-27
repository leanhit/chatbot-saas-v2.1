package com.chatbot.core.message.store.service;

import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.dto.ConversationStatisticsResponse;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.messenger.ChannelMessengerService;
import com.chatbot.core.kernel.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Spy;
import com.chatbot.core.message.store.mapper.ConversationStatisticsMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ConversationStatisticsServiceTest {

    @Mock
    private ConversationRepository conversationRepo;
    
    @Mock
    private MessageRepository messageRepo;
    
    @Mock
    private ChannelMessengerService channelMessengerService;

    @Spy
    private ConversationStatisticsMapper conversationStatisticsMapper = new ConversationStatisticsMapper();

    @InjectMocks
    private ConversationStatisticsService statisticsService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
    }
    
    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void testGetConversationStatistics() {
        String ownerId = "owner-1";
        Long tenantId = 1L;

        when(conversationRepo.countByTenantId(tenantId)).thenReturn(100L);
        when(conversationRepo.countByTenantIdAndCreatedAtAfter(eq(tenantId), any(LocalDateTime.class))).thenReturn(20L);
        when(conversationRepo.countDistinctActiveUsers(eq(tenantId), any(LocalDateTime.class))).thenReturn(15L);
        when(conversationRepo.countByTenantIdAndIsTakenOverByAgent(tenantId, true)).thenReturn(5L);
        when(messageRepo.countByConversationTenantId(tenantId)).thenReturn(1000L);
        when(messageRepo.countByConversationTenantIdAndCreatedAtAfter(eq(tenantId), any(LocalDateTime.class))).thenReturn(50L);
        when(messageRepo.countBySenderAndTenantId("bot", tenantId)).thenReturn(800L);
        when(channelMessengerService.countActiveConnections(tenantId)).thenReturn(3L);

        ConversationStatisticsResponse stats = statisticsService.getConversationStatistics(ownerId);

        assertEquals(100L, stats.totalConversations());
        assertEquals(15L, stats.activeUsers());
        assertEquals(50L, stats.pendingMessages());
        assertEquals(5L, stats.activeTakeovers());
        assertEquals(1000L, stats.totalMessages());
        assertEquals(800L, stats.botResponses());
        assertEquals(3L, stats.activeConnections());
        assertEquals(20.0, stats.growthRate(), 0.01);
        assertEquals(80.0, stats.responseRate(), 0.01);
    }
}
