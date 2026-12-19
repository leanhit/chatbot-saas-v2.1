package com.chatbot.core.customer.dto;

import com.chatbot.core.customer.model.CustomerPipelineStage;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record UpdateCustomerStageRequest(
        @NotNull CustomerPipelineStage stage,
        @NotNull @PositiveOrZero Long expectedVersion,
        @Size(max = 1000) String reason
) {}
