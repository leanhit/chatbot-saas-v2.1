package com.chatbot.core.customer.port;

import java.time.LocalDateTime;

public record ChannelCustomerProfile(
        String externalId,
        String displayName,
        String profilePicture,
        boolean completed,
        LocalDateTime updatedAt) {
}
