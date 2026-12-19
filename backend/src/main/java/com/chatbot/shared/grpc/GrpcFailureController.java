package com.chatbot.shared.grpc;

import com.chatbot.shared.infrastructure.model.GrpcCallFailure;
import com.chatbot.shared.infrastructure.repository.GrpcCallFailureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;

/**
 * Inspect recorded failed gRPC calls.
 */
@RestController
@RequestMapping("/api/admin/dlq/grpc")
@Slf4j
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class GrpcFailureController {

    private final GrpcCallFailureRepository repository;
    private final com.chatbot.shared.grpc.mapper.GrpcFailureMapper grpcFailureMapper;

    @GetMapping("/failures")
    public ResponseEntity<ApiResponse<List<com.chatbot.shared.grpc.dto.GrpcCallFailureResponse>>> listFailures(
            @RequestParam(required = false) String method) {
        if (method != null && !method.isBlank()) {
            return ResponseEntity.ok(ApiResponse.success(repository.findTop100ByMethodOrderByOccurredAtDesc(method).stream()
                    .map(grpcFailureMapper::toResponse).toList()));
        }
        return ResponseEntity.ok(ApiResponse.success(repository.findTop100ByOrderByOccurredAtDesc().stream()
                .map(grpcFailureMapper::toResponse).toList()));
    }

    @GetMapping("/failures/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> stats() {
        long total = repository.count();
        return ResponseEntity.ok(ApiResponse.success(Map.of("totalFailures", total)));
    }
}
