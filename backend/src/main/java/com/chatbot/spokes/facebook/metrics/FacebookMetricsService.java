package com.chatbot.spokes.facebook.metrics;

import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import com.chatbot.spokes.facebook.webhook.model.FacebookMessageType;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class FacebookMetricsService {

    private final MeterRegistry meterRegistry;
    private final AtomicInteger webhookAppSecretConfigured = new AtomicInteger(-1);

    public FacebookMetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        Gauge.builder(
                        "facebook.webhook.app_secret.configured",
                        webhookAppSecretConfigured,
                        AtomicInteger::get)
                .description("Whether Facebook webhook signature verification has a configured app secret")
                .register(meterRegistry);
    }

    public void recordWebhookAppSecretConfigured(boolean configured) {
        webhookAppSecretConfigured.set(configured ? 1 : 0);
    }

    public void recordSignatureCheck(boolean accepted) {
        recordSignatureCheck(accepted, accepted ? null : SignatureFailureReason.UNKNOWN);
    }

    public void recordSignatureCheck(boolean accepted, SignatureFailureReason reason) {
        counter("facebook.webhook.signature.checks",
                "result", accepted ? "accepted" : "rejected");
        if (!accepted) {
            SignatureFailureReason safeReason = reason == null ? SignatureFailureReason.UNKNOWN : reason;
            counter("facebook.webhook.signature.failures",
                    "reason", safeReason.label);
        }
    }

    public void recordKafkaFallback() {
        counter("facebook.webhook.kafka.fallbacks");
    }

    public void recordInboundDeadLetter() {
        counter("facebook.webhook.kafka.dlt");
    }

    public void recordAmbiguousPageMapping() {
        counter("facebook.webhook.ambiguous_page");
    }

    public void recordInboundDuplicate() {
        counter("facebook.webhook.dedup.duplicates");
    }

    public void recordInboundProcessing(
            FacebookMessageType type, String outcome, long durationNanos) {
        String eventType = type == null ? "unknown" : type.name().toLowerCase();
        counter("facebook.webhook.events",
                "type", eventType, "outcome", outcome);
        Timer.builder("facebook.webhook.event.processing")
                .tag("type", eventType)
                .tag("outcome", outcome)
                .register(meterRegistry)
                .record(durationNanos, TimeUnit.NANOSECONDS);
    }

    public void recordOutboundResult(FacebookOutboundMessage.Status status) {
        recordOutboundResult(status, 1.0);
    }

    public void recordOutboundResult(
            FacebookOutboundMessage.Status status, double count) {
        if (count <= 0) return;
        counter("facebook.outbound.messages",
                new String[]{"status", status.name().toLowerCase()}, count);
    }

    public void recordTokenExpired() {
        counter("facebook.token.health.expired");
    }

    public void recordTokenExpiringSoon() {
        counter("facebook.token.health.expiring_soon");
    }

    public void recordTokenRevocationSuspected() {
        counter("facebook.token.health.revocation_suspected");
    }

    public enum SignatureFailureReason {
        MISSING_APP_SECRET("app_secret_missing"),
        MISSING_SIGNATURE("signature_missing"),
        SIGNATURE_MISMATCH("signature_mismatch"),
        VERIFICATION_DISABLED_IN_PRODUCTION("verification_disabled_in_production"),
        VERIFICATION_ERROR("verification_error"),
        UNKNOWN("unknown");

        private final String label;

        SignatureFailureReason(String label) {
            this.label = label;
        }
    }

    private void counter(String name, String... tags) {
        counter(name, tags, 1.0);
    }

    private void counter(String name, String[] tags, double count) {
        Counter.builder(name).tags(tags).register(meterRegistry).increment(count);
    }
}
