package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.MessageResponse;
import com.chatbot.core.message.store.model.Message;
import org.springframework.stereotype.Component;

/**
 * Mapper chuyển đổi Message entity ↔ DTO.
 * Là Spring @Component để có thể inject và mock trong test.
 */
@Component
public class MessageMapper {

    /**
     * Chuyển đổi đối tượng Message (Entity) sang MessageResponse.
     *
     * @param m      Message entity
     * @param isMine true = tin nhắn hiển thị bên phải (của mình)
     * @return MessageResponse
     */
    public MessageResponse toDto(Message m, boolean isMine) {
        return new MessageResponse(
                m.getId(),
                m.getConversationId(),
                m.getSender(),
                m.getContent(),
                m.getRawPayload(),
                m.getMessageType(),
                m.getExternalMessageId(),
                m.getIsRead(),
                m.getSentTime(),
                m.getCreatedAt(),
                isMine,
                null
        );
    }
}