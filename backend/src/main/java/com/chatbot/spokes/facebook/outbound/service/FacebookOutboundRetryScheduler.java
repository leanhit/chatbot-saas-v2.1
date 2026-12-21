package com.chatbot.spokes.facebook.outbound.service;

import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Component
@RequiredArgsConstructor
@Slf4j
public class FacebookOutboundRetryScheduler {

    private final FacebookOutboundService outboundService;

    @Scheduled(fixedDelayString = "${facebook.outbound.retry.fixed-delay-ms:30000}")
    public void processDueMessages() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        int interrupted = outboundService.moveStaleProcessingToDlq(now);
        if (interrupted > 0) {
            log.error("Moved {} interrupted Facebook outbound messages to DLQ", interrupted);
        }

        for (FacebookOutboundMessage due : outboundService.dueMessages(now)) {
            FacebookOutboundMessage result = outboundService.sendNow(due);
            if (result.getStatus() == FacebookOutboundMessage.Status.DLQ) {
                log.warn("Facebook outbound message {} moved to DLQ after retry",
                        result.getId());
            }
        }
    }
}
