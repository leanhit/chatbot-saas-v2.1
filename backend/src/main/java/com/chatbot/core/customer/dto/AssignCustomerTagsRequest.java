package com.chatbot.core.customer.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record AssignCustomerTagsRequest(
        @NotNull Long customerProfileId,
        @NotEmpty Set<@NotNull Long> tagIds
) {}
