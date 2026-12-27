package com.chatbot.core.kernel.grpc;

import com.chatbot.core.kernel.infrastructure.model.GrpcCallFailure;
import com.chatbot.core.kernel.infrastructure.repository.GrpcCallFailureRepository;
import io.grpc.Status;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GrpcFailureRecorderTest {

    @Test
    void redactsSecretsAndCapsRecordedDescription() {
        GrpcCallFailureRepository repository = mock(GrpcCallFailureRepository.class);
        GrpcFailureRecorder recorder = new GrpcFailureRecorder(repository);
        String description = "Authorization=Bearer abc.def token: secret-value " + "x".repeat(600);

        recorder.record("tenant.Service/Get", Status.INTERNAL.withDescription(description));

        ArgumentCaptor<GrpcCallFailure> captor = ArgumentCaptor.forClass(GrpcCallFailure.class);
        verify(repository).save(captor.capture());
        String stored = captor.getValue().getStatusDescription();
        assertNotNull(stored);
        assertTrue(stored.length() <= 500);
        assertFalse(stored.contains("abc.def"));
        assertTrue(stored.contains("[REDACTED]"));
    }
}
