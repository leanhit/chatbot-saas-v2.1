package com.chatbot.core.tenantgrpc;

import com.chatbot.core.tenantgrpc.port.GrpcAuthenticatedPrincipal;
import com.chatbot.core.tenantgrpc.port.GrpcUserAuthenticator;
import io.grpc.Metadata;
import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import lombok.RequiredArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * gRPC Authentication Interceptor
 * Validates JWT tokens from gRPC metadata before processing any request.
 * 
 * Security: All gRPC mutations require valid JWT authentication.
 * Read-only operations may be allowed without auth for public endpoints.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class GrpcAuthInterceptor implements ServerInterceptor {

    private final GrpcUserAuthenticator userAuthenticator;

    public static final Context.Key<GrpcAuthenticatedPrincipal> USER_DETAILS =
            Context.key("grpc-user-details");
    public static final Context.Key<Boolean> INTERNAL_SERVICE =
            Context.key("grpc-internal-service");

    private static final Metadata.Key<String> AUTHORIZATION_KEY = 
        Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static final Metadata.Key<String> INTERNAL_TOKEN_KEY =
            Metadata.Key.of("x-internal-service-token", Metadata.ASCII_STRING_MARSHALLER);

    @Value("${app.internal.api-key}")
    private String internalApiKey;

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call,
            Metadata headers,
            ServerCallHandler<ReqT, RespT> next) {

        String token = extractToken(headers);
        String internalToken = headers.get(INTERNAL_TOKEN_KEY);

        if (internalApiKey != null
                && !internalApiKey.isBlank()
                && internalToken != null
                && !internalToken.isBlank()
                && MessageDigest.isEqual(internalToken.getBytes(StandardCharsets.UTF_8),
                        internalApiKey.getBytes(StandardCharsets.UTF_8))) {
            Context context = Context.current().withValue(INTERNAL_SERVICE, true);
            return Contexts.interceptCall(context, call, headers, next);
        }

        if (token == null || token.trim().isEmpty()) {
            log.warn("❌ [gRPC Auth] Missing authorization token");
            call.close(Status.UNAUTHENTICATED.withDescription("Missing authorization token"), headers);
            return new ServerCall.Listener<ReqT>() {};
        }

        try {
            var userDetails = userAuthenticator.authenticate(token);
            if (userDetails.isPresent()) {
                GrpcAuthenticatedPrincipal principal = userDetails.get();
                log.info("✅ [gRPC Auth] Authenticated user: {} for method: {}",
                        principal.getUsername(), call.getMethodDescriptor().getFullMethodName());
                Context context = Context.current().withValue(USER_DETAILS, principal);
                return Contexts.interceptCall(context, call, headers, next);
            }
        } catch (Exception e) {
            log.error("❌ [gRPC Auth] Token validation failed: {}", e.getMessage());
        }

        log.warn("❌ [gRPC Auth] Invalid token for method: {}", call.getMethodDescriptor().getFullMethodName());
        call.close(Status.UNAUTHENTICATED.withDescription("Invalid or expired token"), headers);
        return new ServerCall.Listener<ReqT>() {};
    }

    private String extractToken(Metadata headers) {
        String authHeader = headers.get(AUTHORIZATION_KEY);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return authHeader;
    }
}
