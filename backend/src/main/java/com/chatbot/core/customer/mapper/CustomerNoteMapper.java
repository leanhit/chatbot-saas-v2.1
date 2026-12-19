package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.CustomerNoteResponse;
import com.chatbot.core.customer.model.CustomerNote;
import org.springframework.stereotype.Component;

/**
 * Mapping CustomerNote → CustomerNoteResponse.
 */
@Component
public class CustomerNoteMapper {

    public CustomerNoteResponse toResponse(CustomerNote n) {
        if (n == null) return null;
        return CustomerNoteResponse.builder()
            .id(n.getId())
            .customerProfileId(n.getCustomerProfileId())
            .authorId(n.getAuthorId())
            .authorName(n.getAuthorName())
            .content(n.getContent())
            .createdAt(n.getCreatedAt())
            .build();
    }
}
