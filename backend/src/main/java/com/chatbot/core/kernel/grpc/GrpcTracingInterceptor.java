package com.chatbot.core.kernel.grpc;

import io.grpc.*;
import io.micrometer.tracing.Tracer;
import org.springframework.stereotype.Component;
import org.slf4j.MDC;

/**
 * gRPC Interceptor for distributed tracing
 * Propagates trace context via gRPC metadata
 */
@Component
public class GrpcTracingInterceptor implements ClientInterceptor, ServerInterceptor {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GrpcTracingInterceptor.class);

    private final Tracer tracer;

    public GrpcTracingInterceptor(Tracer tracer) {
        this.tracer = tracer;
    }

    @Override
    public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(
            MethodDescriptor<ReqT, RespT> method, CallOptions callOptions, Channel next) {
        
        return new ForwardingClientCall.SimpleForwardingClientCall<>(next.newCall(method, callOptions)) {
            @Override
            public void start(Listener<RespT> responseListener, Metadata headers) {
                // Inject trace context into gRPC metadata
                io.micrometer.tracing.Span currentSpan = tracer.currentSpan();
                if (currentSpan != null) {
                    String traceId = currentSpan.context().traceId();
                    String spanId = currentSpan.context().spanId();
                    if (traceId != null && spanId != null) {
                        // W3C traceparent format: 00-{traceId}-{spanId}-{flags}
                        String traceparent = "00-" + traceId + "-" + spanId + "-01";
                        headers.put(Metadata.Key.of("traceparent", Metadata.ASCII_STRING_MARSHALLER), traceparent);
                    }
                }
                
                super.start(responseListener, headers);
            }
        };
    }

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call, Metadata headers, ServerCallHandler<ReqT, RespT> next) {
        
        // Extract trace context from gRPC metadata
        String traceparent = headers.get(Metadata.Key.of("traceparent", Metadata.ASCII_STRING_MARSHALLER));
        if (traceparent != null) {
            // Parse W3C traceparent format
            String[] parts = traceparent.split("-");
            if (parts.length >= 3) {
                String traceId = parts[1];
                String spanId = parts[2];
                if (traceId.matches("[0-9a-fA-F]{32}") && spanId.matches("[0-9a-fA-F]{16}")) {
                    MDC.put("traceId", traceId);
                    MDC.put("spanId", spanId);
                    log.debug("Extracted trace context from gRPC: traceId={}, spanId={}", traceId, spanId);
                }
            }
        }
        ServerCall.Listener<ReqT> listener;
        try {
            listener = next.startCall(call, headers);
        } finally {
            MDC.remove("traceId");
            MDC.remove("spanId");
        }
        return new ForwardingServerCallListener.SimpleForwardingServerCallListener<>(listener) {
            @Override
            public void onComplete() {
                try {
                    super.onComplete();
                } finally {
                    MDC.remove("traceId");
                    MDC.remove("spanId");
                }
            }

            @Override
            public void onCancel() {
                try {
                    super.onCancel();
                } finally {
                    MDC.remove("traceId");
                    MDC.remove("spanId");
                }
            }
        };
    }
}
