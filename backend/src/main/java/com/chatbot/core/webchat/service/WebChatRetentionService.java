package com.chatbot.core.webchat.service;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * PII retention cho web chat: sau N ngày không hoạt động,
 * xóa toàn bộ message và ẩn danh thông tin visitor trên conversation.
 * Conversation row được giữ lại để bảo toàn thống kê.
 *
 * Cấu hình: webchat.retention.days (mặc định 365, <= 0 = tắt).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WebChatRetentionService {

    private static final String PURGED_PREFIX = "purged_";

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;

    @Value("${webchat.retention.days:365}")
    private int retentionDays;

    @Scheduled(cron = "${webchat.retention.cron:0 0 3 * * ?}")
    @Transactional(transactionManager = "messageTransactionManager", rollbackFor = Exception.class)
    public void purgeExpiredVisitorData() {
        if (retentionDays <= 0) {
            return;
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        List<Conversation> expired = conversationRepository
                .findByChannelAndUpdatedAtBeforeAndNotPurged(Channel.WEB, cutoff);
        if (expired.isEmpty()) {
            return;
        }
        log.info("🧹 [WebChatRetention] Purging PII for {} expired web conversations (cutoff={})",
                expired.size(), cutoff);
        int purged = 0;
        for (Conversation c : expired) {
            try {
                messageRepository.deleteByConversationIdAndTenantId(c.getId(), c.getTenantId());
                c.setExternalUserId(PURGED_PREFIX + c.getId());
                c.setUserName(null);
                c.setUserAvatar(null);
                c.setCustomAttributes(null);
                conversationRepository.save(c);
                purged++;
            } catch (Exception e) {
                log.error("❌ [WebChatRetention] Failed to purge conversation {}: {}", c.getId(), e.getMessage());
            }
        }
        log.info("✅ [WebChatRetention] Purged {} / {} conversations", purged, expired.size());
    }
}
