package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.FeedbackResponse;
import com.chatbot.core.customer.model.Feedback;
import org.springframework.stereotype.Component;

@Component
public class FeedbackMapper {

    public FeedbackResponse toResponse(Feedback feedback) {
        if (feedback == null) return null;
        return new FeedbackResponse(
                feedback.getId(),
                feedback.getCustomerProfileId(),
                feedback.getConversationId(),
                feedback.getType() != null ? feedback.getType().name() : null,
                feedback.getSource() != null ? feedback.getSource().name() : null,
                feedback.getRating(),
                feedback.getComment(),
                feedback.getCategory(),
                feedback.getIsAnonymous(),
                feedback.getSubmittedAt(),
                feedback.getReadAt(),
                feedback.getReviewedBy(),
                feedback.getStatus() != null ? feedback.getStatus().name() : null,
                feedback.getAdminResponse(),
                feedback.getResponseAt()
        );
    }
}
