package com.chatbot.core.customer.service;

import com.chatbot.core.customer.model.FollowUp;
import com.chatbot.core.customer.model.FollowUpStatus;
import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.notification.websocket.NotificationWebSocketHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Contract test cho reminder scheduler: không gửi trùng, đúng recipient,
 * timestamp so sánh theo UTC.
 */
@ExtendWith(MockitoExtension.class)
class FollowUpReminderServiceTest {

    @Mock FollowUpService followUpService;
    @Mock AgentRepository agentRepository;
    @Mock NotificationWebSocketHandler notificationWebSocketHandler;

    private FollowUpReminderService service;

    @BeforeEach
    void setUp() {
        service = new FollowUpReminderService(followUpService, agentRepository, notificationWebSocketHandler);
    }

    private FollowUp dueFollowUp(Long id, Long agentId) {
        FollowUp f = FollowUp.builder()
                .id(id)
                .customerProfileId(10L)
                .title("Reminder task")
                .dueAt(LocalDateTime.now().minusHours(1)) // quá hạn → due
                .status(FollowUpStatus.OPEN)
                .assignedAgentId(agentId)
                .build();
        f.setTenantId(1L);
        return f;
    }

    @Test
    void sendsToAssignedAgentUserIdWhenClaimSucceeds() {
        FollowUp f = dueFollowUp(1L, 5L);
        Agent agent = Agent.builder().id(5L).userId(77L).email("a@x.com").tenantId(1L).build();
        when(followUpService.findDueForReminder(any())).thenReturn(List.of(f));
        when(followUpService.claimReminder(1L)).thenReturn(true);
        when(agentRepository.findByIdAndTenantId(5L, 1L)).thenReturn(Optional.of(agent));

        service.sendDueReminders();

        verify(notificationWebSocketHandler).sendToUser(eq(77L), argThat(n ->
                "FOLLOW_UP_DUE".equals(((java.util.Map<?, ?>) n).get("type"))));
    }

    @Test
    void doesNotSendWhenAlreadyClaimed() {
        FollowUp f = dueFollowUp(1L, null);
        when(followUpService.findDueForReminder(any())).thenReturn(List.of(f));
        when(followUpService.claimReminder(1L)).thenReturn(false); // instance khác đã claim

        service.sendDueReminders();

        verify(notificationWebSocketHandler, never()).sendToUser(anyLong(), any());
        verify(notificationWebSocketHandler, never()).sendToUser(anyString(), any());
        verify(notificationWebSocketHandler, never()).broadcastToTenant(any(), any());
    }

    @Test
    void broadcastsToTenantWhenNoAgentAssigned() {
        FollowUp f = dueFollowUp(2L, null);
        when(followUpService.findDueForReminder(any())).thenReturn(List.of(f));
        when(followUpService.claimReminder(2L)).thenReturn(true);

        service.sendDueReminders();

        verify(notificationWebSocketHandler).broadcastToTenant(eq(1L), any());
    }

    @Test
    void skipsCompletedFollowUps() {
        // findDueForReminder chỉ trả OPEN + due + chưa claim — service layer đảm bảo.
        // Test này xác nhận scheduler không tự ý gửi khi list rỗng.
        when(followUpService.findDueForReminder(any())).thenReturn(List.of());

        service.sendDueReminders();

        verify(followUpService, never()).claimReminder(any());
        verify(notificationWebSocketHandler, never()).sendToUser(anyLong(), any());
        verify(notificationWebSocketHandler, never()).sendToUser(anyString(), any());
    }
}
