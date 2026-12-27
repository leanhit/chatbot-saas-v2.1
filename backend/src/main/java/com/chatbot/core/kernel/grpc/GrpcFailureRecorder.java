package com.chatbot.core.kernel.grpc;

import io.grpc.Status;
import com.chatbot.core.kernel.infrastructure.model.GrpcCallFailure;
import com.chatbot.core.kernel.infrastructure.repository.GrpcCallFailureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Best-effort recorder for failed gRPC calls.
 * Never throws — recording failures must not affect call handling.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class GrpcFailureRecorder {

    private final GrpcCallFailureRepository repository;

    public void record(String method, Status status) {
        try {
            GrpcCallFailure failure = GrpcCallFailure.builder()
                    .method(method)
                    .statusCode(status.getCode().name())
                    .statusDescription(redact(status.getDescription()))
                    .build();
            repository.save(failure);
        } catch (Exception e) {
            log.warn("Failed to record gRPC call failure for {}: {}", method, e.getMessage());
        }
    }

    private String redact(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        String sanitized = description
                .replaceAll("(?i)Authorization\\s*=\\s*Bearer\\s+[^\\s,;]+", "Authorization=[REDACTED]")
                .replaceAll("(?i)(authorization|password|secret|token|api[-_]?key)\\s*[=:]\\s*[^\\s,;]+", "$1=[REDACTED]")
                .replaceAll("(?i)(Bearer\\s+)[^\\s,;]+", "$1[REDACTED]");
        if (sanitized.length() <= 500) {
            return sanitized;
        }
        return sanitized.substring(0, 497) + "...";
    }
}
