package com.chatbot.core.kernel.grpc.resilience;

import io.github.resilience4j.retry.Retry;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GrpcResilienceConfigTest {

    @Test
    void retriesTransientGrpcFailuresUpToConfiguredAttempts() {
        Retry retry = new GrpcResilienceConfig()
                .grpcRetryRegistry()
                .retry("tenantGrpcService");
        AtomicInteger attempts = new AtomicInteger();
        StatusRuntimeException failure = Status.UNAVAILABLE.asRuntimeException();

        StatusRuntimeException thrown = assertThrows(
                StatusRuntimeException.class,
                () -> retry.executeSupplier(() -> {
                    attempts.incrementAndGet();
                    throw failure;
                }));

        assertSame(failure, thrown);
        assertEquals(3, attempts.get());
    }

    @Test
    void doesNotRetryInvalidOrUnauthorizedGrpcFailures() {
        for (Status.Code code : List.of(Status.Code.INVALID_ARGUMENT, Status.Code.PERMISSION_DENIED)) {
            Retry retry = new GrpcResilienceConfig()
                    .grpcRetryRegistry()
                    .retry("tenantGrpcService");
            AtomicInteger attempts = new AtomicInteger();
            StatusRuntimeException failure = Status.fromCode(code).asRuntimeException();

            StatusRuntimeException thrown = assertThrows(
                    StatusRuntimeException.class,
                    () -> retry.executeSupplier(() -> {
                        attempts.incrementAndGet();
                        throw failure;
                    }));

            assertSame(failure, thrown);
            assertEquals(1, attempts.get(), () -> "Unexpected retry for " + code);
        }
    }
}
