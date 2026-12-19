package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.TimelineEventResponse;
import com.chatbot.core.customer.model.CustomerNote;
import com.chatbot.core.customer.model.Feedback;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class CustomerTimelineMapper {

    private static final int MAX_MESSAGE_DESCRIPTION_LENGTH = 200;

    public TimelineEventResponse toConversationEvent(Conversation conversation) {
        if (conversation == null) return null;
        return TimelineEventResponse.builder()
                .id("conv-" + conversation.getId())
                .type("conversation")
                .title("Conversation #" + conversation.getId())
                .description(conversation.getStatus() != null ? conversation.getStatus().name() : null)
                .badge(conversation.getChannel() != null ? conversation.getChannel().name() : null)
                .timestamp(conversation.getCreatedAt())
                .referenceId(conversation.getId())
                .build();
    }

    public TimelineEventResponse toMessageEvent(Message message) {
        if (message == null) return null;
        String sender = message.getSender() != null ? message.getSender() : "unknown";
        return TimelineEventResponse.builder()
                .id("msg-" + message.getId())
                .type("message")
                .title(sender + " message")
                .description(truncate(message.getContent()))
                .timestamp(message.getCreatedAt())
                .referenceId(message.getId())
                .build();
    }

    public TimelineEventResponse toFeedbackEvent(Feedback feedback) {
        if (feedback == null) return null;
        String type = feedback.getType() != null ? feedback.getType().name() : "GENERAL";
        return TimelineEventResponse.builder()
                .id("fb-" + feedback.getId())
                .type("feedback")
                .title("Rating " + feedback.getRating() + "/5 — " + type)
                .description(feedback.getComment())
                .badge(feedback.getRating() + "★")
                .timestamp(feedback.getSubmittedAt())
                .referenceId(feedback.getId())
                .build();
    }

    public TimelineEventResponse toNoteEvent(CustomerNote note) {
        if (note == null) return null;
        String author = note.getAuthorName() != null ? note.getAuthorName() : "agent";
        return TimelineEventResponse.builder()
                .id("note-" + note.getId())
                .type("note")
                .title("Note by " + author)
                .description(note.getContent())
                .timestamp(note.getCreatedAt())
                .referenceId(note.getId())
                .build();
    }

    public TimelineEventResponse toFirstContactEvent(LocalDateTime timestamp) {
        return TimelineEventResponse.builder()
                .id("first-contact")
                .type("conversation")
                .title("First contact")
                .timestamp(timestamp)
                .build();
    }

    private String truncate(String content) {
        if (content == null) {
            return null;
        }
        return content.length() <= MAX_MESSAGE_DESCRIPTION_LENGTH
                ? content
                : content.substring(0, MAX_MESSAGE_DESCRIPTION_LENGTH) + "…";
    }
}
