package com.chatbot.spokes.facebook.webhook.controller;

import com.chatbot.core.message.store.takeover.service.TakeoverService;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.service.*;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.outbound.service.FacebookOutboundService;
import com.chatbot.spokes.facebook.webhook.processor.FacebookEventProcessor;
import com.chatbot.spokes.facebook.webhook.repository.FacebookInboundDedupRepository;
import com.chatbot.spokes.facebook.webhook.service.FacebookKafkaProducer;
import com.chatbot.spokes.facebook.webhook.service.FacebookWebhookService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FacebookSignedWebhookReplayTest {

    private static final String APP_SECRET = "test-facebook-app-secret";
    private static final String RAW_PAYLOAD = """
            {"object":"page","entry":[{"id":"page-1","messaging":[{"sender":{"id":"user-1"},"recipient":{"id":"page-1"},"timestamp":1700000000000,"reaction":{"mid":"mid-1","action":"react","emoji":"like"}}]}]}
            """.strip();

    @Test
    void validSignedWebhookReplayIsDeduplicatedByMid() throws Exception {
        FacebookConnectionRepository connectionRepository = mock(FacebookConnectionRepository.class);
        FacebookInboundDedupRepository dedupRepository = mock(FacebookInboundDedupRepository.class);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        FacebookMetricsService metrics = new FacebookMetricsService(registry);
        FacebookConnection connection = activeConnection();
        when(connectionRepository.findByPageIdForWebhook("page-1"))
                .thenReturn(List.of(connection));
        when(connectionRepository.findByTenantIdAndPageId(7L, "page-1"))
                .thenReturn(Optional.of(connection));
        String expectedMid = "reaction:user-1:react:like:mid-1:1700000000000";
        when(dedupRepository.claimForProcessing(
                any(), eq(7L), eq("page-1"), eq(expectedMid), any(), any(), any()))
                .thenReturn(1, 0);

        FacebookEventProcessor processor = eventProcessor(
                connectionRepository, dedupRepository, metrics);
        FacebookWebhookService service = webhookService(connectionRepository, processor, metrics);
        FacebookWebhookController controller = new FacebookWebhookController(
                service, new ObjectMapper());
        String signature = signatureFor(RAW_PAYLOAD);

        assertEquals(HttpStatus.OK, controller.handleWebhookEvent(signature, null, RAW_PAYLOAD).getStatusCode());
        assertEquals(HttpStatus.OK, controller.handleWebhookEvent(signature, null, RAW_PAYLOAD).getStatusCode());

        verify(dedupRepository, times(2)).claimForProcessing(
                any(), eq(7L), eq("page-1"), eq(expectedMid), any(), any(), any());
        verify(dedupRepository, times(1)).markProcessed(
                eq(7L), eq("page-1"), eq(expectedMid), any(), any());
        assertEquals(1.0, registry.counter("facebook.webhook.dedup.duplicates").count());
    }

    @Test
    void invalidSignatureIsRejectedBeforePageLookup() throws Exception {
        FacebookConnectionRepository connectionRepository = mock(FacebookConnectionRepository.class);
        FacebookInboundDedupRepository dedupRepository = mock(FacebookInboundDedupRepository.class);
        FacebookMetricsService metrics = new FacebookMetricsService(new SimpleMeterRegistry());
        FacebookEventProcessor processor = eventProcessor(
                connectionRepository, dedupRepository, metrics);
        FacebookWebhookService service = webhookService(connectionRepository, processor, metrics);
        FacebookWebhookController controller = new FacebookWebhookController(service, new ObjectMapper());

        assertEquals(HttpStatus.UNAUTHORIZED,
                controller.handleWebhookEvent("sha256=invalid", null, RAW_PAYLOAD).getStatusCode());

        verifyNoInteractions(connectionRepository, dedupRepository);
    }

    private FacebookConnection activeConnection() {
        FacebookConnection connection = new FacebookConnection();
        connection.setTenantId(7L);
        connection.setPageId("page-1");
        connection.setEnabled(true);
        connection.setActive(true);
        return connection;
    }

    private FacebookWebhookService webhookService(
            FacebookConnectionRepository connectionRepository,
            FacebookEventProcessor processor,
            FacebookMetricsService metrics) {
        FacebookWebhookService service = new FacebookWebhookService(
                mock(FacebookKafkaProducer.class), connectionRepository, processor, metrics);
        ReflectionTestUtils.setField(service, "appSecret", APP_SECRET);
        ReflectionTestUtils.setField(service, "signatureCheckEnabled", true);
        ReflectionTestUtils.setField(service, "activeProfile", "test");
        return service;
    }

    private FacebookEventProcessor eventProcessor(
            FacebookConnectionRepository connectionRepository,
            FacebookInboundDedupRepository dedupRepository,
            FacebookMetricsService metrics) {
        return new FacebookEventProcessor(
                connectionRepository,
                metrics,
                mock(PennyBotManager.class),
                mock(FacebookOutboundService.class),
                mock(ConversationService.class),
                mock(MessageService.class),
                mock(TakeoverService.class),
                mock(AIEscalationService.class),
                mock(ErrorWorkflow.class),
                mock(ConversationEndWorkflow.class),
                dedupRepository,
                mock(MessageRepository.class));
    }

    private String signatureFor(String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(APP_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }
}
