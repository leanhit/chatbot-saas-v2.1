package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.CustomerTagResponse;
import com.chatbot.core.customer.model.CustomerTag;
import org.springframework.stereotype.Component;

@Component
public class CustomerTagMapper {

    public CustomerTagResponse toResponse(CustomerTag tag) {
        if (tag == null) return null;
        return new CustomerTagResponse(
                tag.getId(),
                tag.getName(),
                tag.getColor(),
                tag.getDescription(),
                Boolean.TRUE.equals(tag.getIsActive())
        );
    }
}
