package com.chatbot.shared.grpc.dto;

import com.chatbot.shared.infrastructure.model.GrpcCallFailure;

import java.time.LocalDateTime;
import lombok.Builder;

@Builder
public record GrpcCallFailureResponse(
        Long id,
        String method,
        String statusCode,
        String statusDescription,
        Long tenantId,
        LocalDateTime occurredAt
) {
}
