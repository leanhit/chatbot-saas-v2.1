package com.chatbot.spokes.facebook.outbound.service;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Set;

@Component
public class FacebookMessagingWindowPolicy {

    private static final Duration STANDARD_WINDOW = Duration.ofHours(24);
    private static final Duration HUMAN_AGENT_WINDOW = Duration.ofDays(7);
    private static final Set<String> ALLOWED_TAGS = Set.of(
            "ACCOUNT_UPDATE",
            "CONFIRMED_EVENT_UPDATE",
            "HUMAN_AGENT",
            "POST_PURCHASE_UPDATE");
    private static final java.util.Map<String, String> TAG_PURPOSES =
            java.util.Map.of(
                    "ACCOUNT_UPDATE", "ACCOUNT_UPDATE",
                    "CONFIRMED_EVENT_UPDATE", "CONFIRMED_EVENT_UPDATE",
                    "HUMAN_AGENT", "HUMAN_AGENT_SUPPORT",
                    "POST_PURCHASE_UPDATE", "POST_PURCHASE_UPDATE");

    public String normalizeMessagingTag(String messagingTag) {
        if (messagingTag == null || messagingTag.isBlank()) return null;
        String normalized = messagingTag.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_TAGS.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported Facebook messaging tag");
        }
        return normalized;
    }

    public String normalizeMessagingTagUseCase(String messagingTag, Object purpose) {
        String normalizedTag = normalizeMessagingTag(messagingTag);
        if (normalizedTag == null) return null;
        if (!(purpose instanceof String purposeText) || purposeText.isBlank()) {
            throw new IllegalArgumentException("Messaging tag purpose is required");
        }
        String normalizedPurpose = purposeText.trim().toUpperCase(Locale.ROOT);
        String requiredPurpose = TAG_PURPOSES.get(normalizedTag);
        if (!requiredPurpose.equals(normalizedPurpose)) {
            throw new IllegalArgumentException("Messaging tag does not match its declared purpose");
        }
        return normalizedTag;
    }

    public boolean validate(LocalDateTime lastUserMessageAt, String messagingTag) {
        return validate(lastUserMessageAt, messagingTag, LocalDateTime.now(ZoneOffset.UTC));
    }

    boolean validate(LocalDateTime lastUserMessageAt,
                     String messagingTag,
                     LocalDateTime now) {
        if (lastUserMessageAt == null || lastUserMessageAt.isAfter(now)) return false;
        Duration age = Duration.between(lastUserMessageAt, now);
        if (age.compareTo(STANDARD_WINDOW) <= 0) return true;

        String normalizedTag = normalizeMessagingTag(messagingTag);
        if (normalizedTag == null) return false;
        return !"HUMAN_AGENT".equals(normalizedTag)
                || age.compareTo(HUMAN_AGENT_WINDOW) <= 0;
    }
}
