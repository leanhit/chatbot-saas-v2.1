package com.chatbot.spokes.facebook.metrics;

import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import com.chatbot.spokes.facebook.webhook.model.FacebookMessageType;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacebookMetricsServiceTest {

    @Test
    void recordsWebhookAndOutboundMetricsWithBoundedLabels() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        FacebookMetricsService metrics = new FacebookMetricsService(registry);

        metrics.recordSignatureCheck(false);
        metrics.recordAmbiguousPageMapping();
        metrics.recordKafkaFallback();
        metrics.recordInboundDeadLetter();
        metrics.recordInboundDuplicate();
        metrics.recordInboundProcessing(FacebookMessageType.TEXT, "processed", 1_000_000);
        metrics.recordOutboundResult(FacebookOutboundMessage.Status.DLQ);
        metrics.recordOutboundResult(FacebookOutboundMessage.Status.DLQ, 2);
        metrics.recordTokenExpired();
        metrics.recordTokenExpiringSoon();
        metrics.recordTokenRevocationSuspected();
        metrics.recordWebhookAppSecretConfigured(false);
        metrics.recordSignatureCheck(false,
                FacebookMetricsService.SignatureFailureReason.SIGNATURE_MISMATCH);

        assertEquals(2.0, registry.counter(
                "facebook.webhook.signature.checks", "result", "rejected").count());
        assertEquals(1.0, registry.counter("facebook.webhook.ambiguous_page").count());
        assertEquals(1.0, registry.counter("facebook.webhook.kafka.fallbacks").count());
        assertEquals(1.0, registry.counter("facebook.webhook.kafka.dlt").count());
        assertEquals(1.0, registry.counter("facebook.webhook.dedup.duplicates").count());
        assertEquals(1.0, registry.counter(
                "facebook.webhook.events",
                "type", "text",
                "outcome", "processed").count());
        assertEquals(1, registry.timer(
                "facebook.webhook.event.processing",
                "type", "text",
                "outcome", "processed").count());
        assertEquals(3.0, registry.counter(
                "facebook.outbound.messages", "status", "dlq").count());
        assertEquals(1.0, registry.counter("facebook.token.health.expired").count());
        assertEquals(1.0, registry.counter("facebook.token.health.expiring_soon").count());
        assertEquals(1.0, registry.counter(
                "facebook.token.health.revocation_suspected").count());
        assertEquals(0.0, registry.get("facebook.webhook.app_secret.configured")
                .gauge().value());
        assertEquals(1.0, registry.counter(
                "facebook.webhook.signature.failures", "reason", "signature_mismatch").count());
    }

    @Test
    void prometheusScrapeUsesAlertRuleMetricNames() {
        PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        FacebookMetricsService metrics = new FacebookMetricsService(registry);

        metrics.recordWebhookAppSecretConfigured(false);
        metrics.recordSignatureCheck(false,
                FacebookMetricsService.SignatureFailureReason.SIGNATURE_MISMATCH);
        metrics.recordKafkaFallback();
        metrics.recordInboundDeadLetter();
        metrics.recordOutboundResult(FacebookOutboundMessage.Status.FAILED);
        metrics.recordOutboundResult(FacebookOutboundMessage.Status.DLQ);
        metrics.recordTokenExpired();
        metrics.recordTokenExpiringSoon();
        metrics.recordTokenRevocationSuspected();

        String scrape = registry.scrape();
        assertTrue(scrape.contains("facebook_webhook_app_secret_configured 0.0"));
        assertTrue(scrape.contains(
                "facebook_webhook_signature_failures_total{reason=\"signature_mismatch\"} 1.0"));
        assertTrue(scrape.contains("facebook_webhook_kafka_fallbacks_total 1.0"));
        assertTrue(scrape.contains("facebook_webhook_kafka_dlt_total 1.0"));
        assertTrue(scrape.contains(
                "facebook_outbound_messages_total{status=\"failed\"} 1.0"));
        assertTrue(scrape.contains(
                "facebook_outbound_messages_total{status=\"dlq\"} 1.0"));
        assertTrue(scrape.contains("facebook_token_health_expired_total 1.0"));
        assertTrue(scrape.contains("facebook_token_health_expiring_soon_total 1.0"));
        assertTrue(scrape.contains("facebook_token_health_revocation_suspected_total 1.0"));
    }
}
