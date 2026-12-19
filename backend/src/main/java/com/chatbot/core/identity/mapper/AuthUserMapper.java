package com.chatbot.core.identity.mapper;

import com.chatbot.core.identity.dto.AuthUserResponse;
import com.chatbot.core.user.model.User;
import org.springframework.stereotype.Component;

@Component
public class AuthUserMapper {

    public AuthUserResponse toResponse(User user) {
        return new AuthUserResponse(
                user.getId(),
                user.getEmail(),
                user.getSystemRole().name()
        );
    }
}
