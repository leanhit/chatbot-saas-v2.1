package com.chatbot.core.kernel.grpc.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GrpcIntegrationExceptionTest {

    @Test
    void preservesMessage() {
        String message = "gRPC service unavailable";
        GrpcIntegrationException exception = new GrpcIntegrationException(message);

        assertEquals(message, exception.getMessage());
    }

    @Test
    void preservesCause() {
        Throwable cause = new RuntimeException("Connection timeout");
        GrpcIntegrationException exception = new GrpcIntegrationException("gRPC service unavailable", cause);

        assertEquals(cause, exception.getCause());
    }

    @Test
    void preservesIntegrationErrorCode() {
        GrpcIntegrationException exception = new GrpcIntegrationException("Test message");

        assertEquals(com.chatbot.shared.exceptions.ErrorCode.INTEGRATION_ERROR, exception.getErrorCode());
    }
}
