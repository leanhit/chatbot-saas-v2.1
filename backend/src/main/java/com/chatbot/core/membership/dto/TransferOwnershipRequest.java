package com.chatbot.core.membership.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransferOwnershipRequest(
        @NotNull
        @Positive
        Long newOwnerId
) {}
