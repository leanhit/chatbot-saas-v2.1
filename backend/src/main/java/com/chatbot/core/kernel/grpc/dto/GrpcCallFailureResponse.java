package com.chatbot.core.kernel.grpc.dto;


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
