package com.chatbot.core.customer.service;

import com.chatbot.core.customer.model.FollowUp;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.notification.websocket.NotificationWebSocketHandler;
import com.chatbot.shared.utils.DateUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Scheduler gửi reminder in-app cho follow-up đến hạn.
 *
 * Chống gửi trùng: mỗi follow-up chỉ được claim 1 lần qua
 * {@code FollowUpRepository.claimReminder} (conditional update trên
 * reminder_sent_at IS NULL) — an toàn kể cả khi chạy nhiều instance.
 *
 * Notification đi qua NotificationWebSocketHandler (in-app realtime).
 * Nếu follow-up chưa gán agent → broadcast trong tenant để member nào
 * cũng thấy trên chuông thông báo.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FollowUpReminderService {

    private final FollowUpService followUpService;
    private final AgentRepository agentRepository;
    private final NotificationWebSocketHandler notificationWebSocketHandler;

    @Scheduled(cron = "${followup.reminder.cron:0 */5 * * * ?}")
    public void sendDueReminders() {
        List<FollowUp> due = followUpService.findDueForReminder(DateUtils.nowUtcLocalDateTime());
        if (due.isEmpty()) {
            return;
        }
        log.info("🔔 [FollowUpReminder] {} follow-ups due for reminder", due.size());
        int sent = 0;
        for (FollowUp f : due) {
            try {
                // Claim trước — nếu instance khác đã claim thì bỏ qua (không gửi trùng)
                if (!followUpService.claimReminder(f.getId())) {
                    continue;
                }
                sendNotification(f);
                sent++;
            } catch (Exception e) {
                log.error("Failed to send follow-up reminder for id={}: {}", f.getId(), e.getMessage());
            }
        }
        log.info("🔔 [FollowUpReminder] Sent {} reminders", sent);
    }

    private void sendNotification(FollowUp f) {
        Map<String, Object> notification = new HashMap<>();
        notification.put("type", "FOLLOW_UP_DUE");
        notification.put("followUpId", f.getId());
        notification.put("customerProfileId", f.getCustomerProfileId());
        notification.put("title", f.getTitle());
        notification.put("dueAt", f.getDueAt() != null ? f.getDueAt().toString() : null);
        notification.put("tenantId", f.getTenantId());
        notification.put("createdAt", DateUtils.nowUtcLocalDateTime().toString());

        if (f.getAssignedAgentId() != null) {
            agentRepository.findByIdAndTenantId(f.getAssignedAgentId(), f.getTenantId()).ifPresentOrElse(
                    agent -> {
                        if (agent.getUserId() != null) {
                            notificationWebSocketHandler.sendToUser(agent.getUserId(), notification);
                        } else {
                            notificationWebSocketHandler.sendToUser(agent.getEmail(), notification);
                        }
                    },
                    () -> notificationWebSocketHandler.broadcastToTenant(f.getTenantId(), notification)
            );
        } else {
            notificationWebSocketHandler.broadcastToTenant(f.getTenantId(), notification);
        }
    }
}
