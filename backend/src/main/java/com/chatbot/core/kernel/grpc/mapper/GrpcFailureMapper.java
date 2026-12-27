package com.chatbot.core.kernel.grpc.mapper;

import com.chatbot.core.kernel.grpc.dto.GrpcCallFailureResponse;
import com.chatbot.core.kernel.infrastructure.model.GrpcCallFailure;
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
