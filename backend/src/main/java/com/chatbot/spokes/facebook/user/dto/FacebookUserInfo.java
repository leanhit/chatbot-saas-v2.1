package com.chatbot.spokes.facebook.user.dto;

import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record FacebookUserInfo(
        String psid,
        String name,
        String profilePic,
        String pageId,
        Integer odooPartnerId,
        LocalDateTime lastInteraction
) {}
