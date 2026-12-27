package com.chatbot.core.kernel.grpc;

import com.chatbot.core.kernel.infrastructure.repository.GrpcCallFailureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class GrpcFailureRetentionScheduler {

    private final GrpcCallFailureRepository repository;

    @Value("${grpc.failure-retention-days:30}")
    private int retentionDays;

    @Scheduled(cron = "${grpc.failure-purge-cron:0 15 3 * * ?}")
    public void purgeExpiredFailures() {
        int retention = Math.max(1, retentionDays);
        int deleted = repository.deleteOlderThan(LocalDateTime.now().minusDays(retention));
        if (deleted > 0) {
            log.info("Purged {} gRPC failure records older than {} days", deleted, retention);
        }
    }
}
