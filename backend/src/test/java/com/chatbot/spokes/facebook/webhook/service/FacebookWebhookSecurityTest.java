package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.webhook.processor.FacebookEventProcessor;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FacebookWebhookSecurityTest {

    @Test
    void missingAppSecretFailsClosed() {
        FacebookMetricsService metrics = mock(FacebookMetricsService.class);
        FacebookWebhookService service = new FacebookWebhookService(
                mock(FacebookKafkaProducer.class),
                mock(FacebookConnectionRepository.class),
                mock(FacebookEventProcessor.class),
                metrics);
        ReflectionTestUtils.setField(service, "signatureCheckEnabled", true);
        ReflectionTestUtils.setField(service, "appSecret", "");

        assertFalse(service.verifySignature("{}", "sha256=anything"));
        verify(metrics).recordSignatureCheck(false,
                FacebookMetricsService.SignatureFailureReason.MISSING_APP_SECRET);
    }

    @Test
    void productionCannotDisableSignatureCheck() {
        FacebookWebhookService service = new FacebookWebhookService(
                mock(FacebookKafkaProducer.class),
                mock(FacebookConnectionRepository.class),
                mock(FacebookEventProcessor.class),
                mock(FacebookMetricsService.class));
        ReflectionTestUtils.setField(service, "signatureCheckEnabled", false);
        ReflectionTestUtils.setField(service, "activeProfile", "production");

        assertFalse(service.verifySignature("{}", null));

        ReflectionTestUtils.setField(service, "activeProfile", "aws, prod");
        assertFalse(service.verifySignature("{}", null));
    }

    @Test
    void verifyWebhookHandlesNullAndMatchesExpectedToken() {
        FacebookWebhookService service = new FacebookWebhookService(
                mock(FacebookKafkaProducer.class),
                mock(FacebookConnectionRepository.class),
                mock(FacebookEventProcessor.class),
                mock(FacebookMetricsService.class));
        ReflectionTestUtils.setField(service, "verifyToken", "expected-token");

        assertTrue(service.verifyWebhook("subscribe", "123", "expected-token"));
        assertFalse(service.verifyWebhook("subscribe", "123", "wrong-token"));
        assertFalse(service.verifyWebhook("subscribe", "123", null));
        assertFalse(service.verifyWebhook("unsubscribe", "123", "expected-token"));
    }

    @Test
    void ambiguousPageAcrossTenantsIsRejected() {
        FacebookConnectionRepository repository = mock(FacebookConnectionRepository.class);
        FacebookConnection a = new FacebookConnection();
        a.setTenantId(1L);
        FacebookConnection b = new FacebookConnection();
        b.setTenantId(2L);
        when(repository.findByPageIdForWebhook("page-1"))
                .thenReturn(List.of(a, b));

        FacebookWebhookService service = new FacebookWebhookService(
                mock(FacebookKafkaProducer.class), repository,
                mock(FacebookEventProcessor.class), mock(FacebookMetricsService.class));

        assertNull(service.findTenantIdByPageId("page-1"));
    }

    @Test
    void activePageWithUniqueTenantIsResolved() {
        FacebookConnectionRepository repository = mock(FacebookConnectionRepository.class);
        FacebookConnection a = new FacebookConnection();
        a.setTenantId(7L);
        when(repository.findByPageIdForWebhook("page-7"))
                .thenReturn(List.of(a));

        FacebookWebhookService service = new FacebookWebhookService(
                mock(FacebookKafkaProducer.class), repository,
                mock(FacebookEventProcessor.class), mock(FacebookMetricsService.class));

        assertEquals(7L, service.findTenantIdByPageId("page-7"));
    }

    @Test
    void signatureMismatchHasAReasonSpecificMetric() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        FacebookMetricsService metrics = new FacebookMetricsService(registry);
        FacebookWebhookService service = new FacebookWebhookService(
                mock(FacebookKafkaProducer.class),
                mock(FacebookConnectionRepository.class),
                mock(FacebookEventProcessor.class),
                metrics);
        ReflectionTestUtils.setField(service, "signatureCheckEnabled", true);
        ReflectionTestUtils.setField(service, "appSecret", "test-secret");

        assertFalse(service.verifySignature("{}", "sha256=not-a-valid-signature"));
        assertEquals(1.0, registry.counter(
                "facebook.webhook.signature.failures",
                "reason", "signature_mismatch").count());
    }
}
