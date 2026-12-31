package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.ConversationResponse;
import com.chatbot.core.message.store.model.Conversation;
import org.springframework.stereotype.Component;

// Thêm @Component để Spring có thể inject được vào Controller
@Component
public class ConversationMapper {

    /**
     * Chuyển đổi đối tượng Conversation (Entity) sang ConversationResponse (Dữ liệu truyền tải cho UI).
     * * Lưu ý: Các trường lastMessageContent và hasUnreadMessages 
     * không thể ánh xạ trực tiếp từ một đối tượng Conversation duy nhất
     * và cần được set ở tầng Service (sau khi truy vấn thêm từ Message và logic).
     */
    public ConversationResponse toDto(Conversation c) {
        if (c == null) {
            return null;
        }
        return toDto(c, null, null, null, null);
    }

    public ConversationResponse toDto(
            Conversation c,
            String lastMessageContent,
            Boolean hasUnreadMessages) {
        return toDto(c, lastMessageContent, hasUnreadMessages, null, null);
    }

    public ConversationResponse toDto(
            Conversation c,
            String lastMessageContent,
            Boolean hasUnreadMessages,
            String connectionStatus,
            String connectionName) {
        if (c == null) {
            return null;
        }
        return new ConversationResponse(
                c.getId(),
                c.getConnectionId(),
                c.getOwnerId(),
                c.getExternalUserId(),
                c.getUserName(),
                c.getUserAvatar(),
                c.getStatus() != null ? c.getStatus().getValue() : null,
                c.getChannel() != null ? c.getChannel().name() : null,
                c.getTags(),
                c.getLastMessageId(),
                c.getAgentAssignedId(),
                c.getIsClosedByAgent(),
                c.getIsTakenOverByAgent(),
                lastMessageContent,
                hasUnreadMessages,
                c.getUserSatisfactionRating(),
                c.getResolutionStatus(),
                c.getResolutionTime(),
                c.getUpdatedAt(),
                c.getCreatedAt(),
                null,
                connectionStatus,
                connectionName
        );
    }
}