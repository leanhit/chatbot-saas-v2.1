package com.chatbot.core.message.store.port;

public record ConversationNotificationData(
        Long conversationId,
        String userName,
        String externalUserId,
        String customerTier,
        Integer slaBreachCount) {

    public String customerDisplayName() {
        return userName != null ? userName : externalUserId;
    }
}
