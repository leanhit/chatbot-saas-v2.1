package com.chatbot.core.penny.service;

import com.chatbot.core.penny.model.AiUsageLog;
import com.chatbot.core.penny.repository.AiUsageLogRepository;
import com.chatbot.core.message.usage.service.UsageBillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.UUID;

/**
 * AiUsageLogService — ghi AI usage log bất đồng bộ (Epic 3.1).
 * Không bao giờ throw — logging failure không được ảnh hưởng luồng chat.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiUsageLogService {

    private final AiUsageLogRepository aiUsageLogRepository;
    private final UsageBillingService usageBillingService;

    /** Giá USD / 1M tokens (input, output) — ước tính thô, cập nhật khi đổi model. */
    private static final Map<String, double[]> MODEL_PRICING = Map.of(
            "gpt-4o-mini", new double[]{0.15, 0.60},
            "gpt-4o", new double[]{2.50, 10.00},
            "gpt-3.5-turbo", new double[]{0.50, 1.50},
            "claude-3-5-sonnet", new double[]{3.00, 15.00},
            "gemini-1.5-flash", new double[]{0.075, 0.30}
    );

    @Async("taskExecutor")
    public void record(Long tenantId, String botId, String requestType, String model,
                       Integer promptTokens, Integer completionTokens, Integer totalTokens,
                       String status, String errorMessage) {
        try {
            AiUsageLog entry = AiUsageLog.builder()
                    .id(UUID.randomUUID())
                    .tenantId(tenantId)
                    .botId(botId)
                    .requestType(requestType)
                    .model(model)
                    .promptTokens(promptTokens)
                    .completionTokens(completionTokens)
                    .totalTokens(totalTokens)
                    .costUsd(estimateCost(model, promptTokens, completionTokens))
                    .status(status != null ? status : "SUCCESS")
                    .errorMessage(errorMessage != null && errorMessage.length() > 500
                            ? errorMessage.substring(0, 500) : errorMessage)
                    .build();
            aiUsageLogRepository.save(entry);
            if (usageBillingService != null && "SUCCESS".equals(entry.getStatus())
                    && totalTokens != null && totalTokens > 0) {
                usageBillingService.recordEvent(tenantId, null,
                        UsageBillingService.EVENT_AI_TOKEN, totalTokens,
                        "ai_usage:" + entry.getId(), "requestType=" + requestType);
            }
        } catch (Exception e) {
            log.warn("⚠️ Failed to write AI usage log: {}", e.getMessage());
        }
    }

    private BigDecimal estimateCost(String model, Integer promptTokens, Integer completionTokens) {
        if (model == null || promptTokens == null || completionTokens == null) return null;
        double[] pricing = MODEL_PRICING.entrySet().stream()
                .filter(e -> model.toLowerCase().contains(e.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
        if (pricing == null) return null;
        double cost = (promptTokens * pricing[0] + completionTokens * pricing[1]) / 1_000_000.0;
        return BigDecimal.valueOf(cost).setScale(6, RoundingMode.HALF_UP);
    }
}
