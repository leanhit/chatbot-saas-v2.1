package com.chatbot.core.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCustomerTagRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 20) String color,
        @Size(max = 500) String description
) {}
