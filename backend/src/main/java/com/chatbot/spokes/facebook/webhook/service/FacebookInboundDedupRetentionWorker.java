package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.spokes.facebook.webhook.repository.FacebookInboundDedupRepository;
import com.chatbot.shared.utils.DateUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class FacebookInboundDedupRetentionWorker {

    private final FacebookInboundDedupRepository repository;

    @Value("${facebook.inbound-dedup.retention-days:0}")
    private int retentionDays;

    @Scheduled(cron = "${facebook.inbound-dedup.retention-cron:0 30 3 * * ?}")
    @Transactional(transactionManager = "spokesTransactionManager")
    public int purgeExpired() {
        if (retentionDays <= 0) {
            return 0;
        }
        LocalDateTime cutoff = DateUtils.nowUtcLocalDateTime()
                .minusDays(retentionDays);
        int deleted = repository.purgeTerminalBefore(cutoff);
        if (deleted > 0) {
            log.info("Purged {} terminal Facebook inbound dedup records", deleted);
        }
        return deleted;
    }
}
