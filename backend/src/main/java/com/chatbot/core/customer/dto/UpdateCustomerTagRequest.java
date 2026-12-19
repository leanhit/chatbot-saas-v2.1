package com.chatbot.core.customer.dto;

import jakarta.validation.constraints.Size;

public record UpdateCustomerTagRequest(
        @Size(max = 100) String name,
        @Size(max = 20) String color,
        @Size(max = 500) String description,
        Boolean isActive
) {}
