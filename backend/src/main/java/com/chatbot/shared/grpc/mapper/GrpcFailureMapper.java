package com.chatbot.shared.grpc.mapper;

import com.chatbot.shared.grpc.dto.GrpcCallFailureResponse;
import com.chatbot.shared.infrastructure.model.GrpcCallFailure;
import org.springframework.stereotype.Component;

/**
 * Mapping GrpcCallFailure → GrpcCallFailureResponse.
 */
@Component
public class GrpcFailureMapper {

    public GrpcCallFailureResponse toResponse(GrpcCallFailure f) {
        if (f == null) return null;
        return GrpcCallFailureResponse.builder()
                .id(f.getId()).method(f.getMethod()).statusCode(f.getStatusCode())
                .statusDescription(f.getStatusDescription()).tenantId(f.getTenantId())
                .occurredAt(f.getOccurredAt())
                .build();
    }
}
