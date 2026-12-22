package com.chatbot.core.payment.service;

import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.common.metrics.PaymentMetricsService;
import com.chatbot.core.payment.gateway.model.Webhook;
import com.chatbot.core.payment.gateway.model.Webhook.WebhookEventType;
import com.chatbot.core.payment.gateway.model.WebhookDeadLetter;
import com.chatbot.core.payment.gateway.model.WebhookDeliveryOutbox;
import com.chatbot.core.payment.gateway.repository.WebhookDeadLetterRepository;
import com.chatbot.core.payment.gateway.repository.WebhookDeliveryOutboxRepository;
import com.chatbot.core.payment.gateway.repository.WebhookRepository;
import com.chatbot.core.payment.gateway.service.WebhookService;
import com.chatbot.core.payment.gateway.service.WebhookSignatureService;
import com.chatbot.core.payment.common.event.PaymentCompletedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SimplePaymentWebhookIntegrationTest {

    @Mock
    private WebhookRepository webhookRepository;

    @Mock
    private WebhookDeadLetterRepository webhookDeadLetterRepository;

    @Mock
    private WebhookDeliveryOutboxRepository webhookDeliveryOutboxRepository;

    @Mock
    private WebhookSignatureService webhookSignatureService;

    @Mock
    private PaymentAuditService paymentAuditService;

    @Mock
    private PaymentMetricsService paymentMetricsService;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private WebClient webClient;

    private WebhookService webhookService;

    private Webhook testWebhook;
    private WebClient.RequestBodyUriSpec requestBodyUriSpec;
    private WebClient.RequestBodySpec requestBodySpec;
    private WebClient.RequestHeadersSpec<?> requestHeadersSpec;
    private WebClient.ResponseSpec responseSpec;

    @BeforeEach
    void setUp() {
        webhookService = new WebhookService(
                webhookRepository,
                webhookDeadLetterRepository,
                webhookDeliveryOutboxRepository,
                webhookSignatureService,
                paymentAuditService,
                paymentMetricsService,
                objectMapper,
                webClient
        );

        testWebhook = Webhook.builder()
                .id(1L)
                .name("Test Webhook")
                .url("https://example.com/webhook")
                .secret("test-secret")
                .isActive(true)
                .build();

        requestBodyUriSpec = mock(WebClient.RequestBodyUriSpec.class);
        requestBodySpec = mock(WebClient.RequestBodySpec.class);
        requestHeadersSpec = mock(WebClient.RequestHeadersSpec.class);
        responseSpec = mock(WebClient.ResponseSpec.class);
        ReflectionTestUtils.setField(webhookService, "webhookRetryDelayMs", 0L);
    }

    @AfterEach
    void tearDown() {
        reset(webhookRepository, objectMapper);
    }

    @Test
    void testCreateWebhook_SavesToDatabase() {
        when(webhookRepository.existsByUrl(anyString())).thenReturn(false);
        when(webhookRepository.save(any(Webhook.class))).thenReturn(testWebhook);

        Webhook result = webhookService.createWebhook(testWebhook);

        assertNotNull(result);
        verify(webhookRepository, times(1)).existsByUrl(anyString());
        verify(webhookRepository, times(1)).save(any(Webhook.class));
    }

    @Test
    void testCreateWebhook_UrlAlreadyExists() {
        when(webhookRepository.existsByUrl(anyString())).thenReturn(true);

        assertThrows(RuntimeException.class, () -> {
            webhookService.createWebhook(testWebhook);
        });

        verify(webhookRepository, times(1)).existsByUrl(anyString());
        verify(webhookRepository, never()).save(any(Webhook.class));
    }

    @Test
    void paymentEventIsPersistedToOutboxWithoutCallingWebhookBeforeCommit() throws Exception {
        String payloadJson = "{\"referenceCode\":\"REF-1\",\"event\":\"payment.completed\"}";
        when(webhookRepository.findActiveWebhooksForEvent(WebhookEventType.PAYMENT_COMPLETED))
            .thenReturn(java.util.List.of(testWebhook));
        when(objectMapper.writeValueAsString(anyMap())).thenReturn(payloadJson);

        webhookService.handlePaymentCompletedEvent(new PaymentCompletedEvent(
            this, "REF-1", 1L, 2L, new BigDecimal("10000"), "VND",
            "BANK-1", null, LocalDateTime.now(), "test"));

        org.mockito.ArgumentCaptor<WebhookDeliveryOutbox> outboxCaptor =
            org.mockito.ArgumentCaptor.forClass(WebhookDeliveryOutbox.class);
        verify(webhookDeliveryOutboxRepository).save(outboxCaptor.capture());
        WebhookDeliveryOutbox outbox = outboxCaptor.getValue();
        assertEquals("REF-1", outbox.getPaymentReferenceCode());
        assertEquals("PAYMENT_COMPLETED", outbox.getEventType());
        assertEquals(payloadJson, outbox.getPayload());
        assertEquals("PENDING", outbox.getStatus());
        verify(webClient, never()).post();
    }

    @Test
    void dispatchPendingWebhookDeliveryMarksSuccessAndUsesStableDeliveryId() throws Exception {
        UUID deliveryId = UUID.randomUUID();
        WebhookDeliveryOutbox delivery = pendingDelivery(deliveryId, 0, 3);
        when(webhookDeliveryOutboxRepository
            .findTop5ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(anyString(), any()))
            .thenReturn(java.util.List.of(delivery));
        when(webhookRepository.findById(1L)).thenReturn(java.util.Optional.of(testWebhook));
        when(webhookSignatureService.generateSignature(delivery.getPayload(), "test-secret"))
            .thenReturn("signature");
        stubWebClient();
        when(responseSpec.bodyToMono(String.class)).thenReturn(Mono.just("ok"));

        webhookService.dispatchPendingWebhookDeliveries();

        assertEquals("SENT", delivery.getStatus());
        assertNotNull(delivery.getProcessedAt());
        verify(requestBodySpec).bodyValue(delivery.getPayload());
        verify(requestBodySpec).header("X-Webhook-Delivery-Id", deliveryId.toString());
        verify(paymentMetricsService).incrementWebhookSent();
    }

    @Test
    void dispatchPendingWebhookDeliveryRetriesAfterRestartableFailure() throws Exception {
        UUID deliveryId = UUID.randomUUID();
        WebhookDeliveryOutbox delivery = pendingDelivery(deliveryId, 0, 2);
        when(webhookDeliveryOutboxRepository
            .findTop5ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(anyString(), any()))
            .thenReturn(java.util.List.of(delivery), java.util.List.of(delivery));
        when(webhookRepository.findById(1L)).thenReturn(java.util.Optional.of(testWebhook));
        when(webhookSignatureService.generateSignature(delivery.getPayload(), "test-secret"))
            .thenReturn("signature");
        stubWebClient();
        when(responseSpec.bodyToMono(String.class))
            .thenReturn(Mono.error(new RuntimeException("temporary failure")), Mono.just("ok"));

        webhookService.dispatchPendingWebhookDeliveries();

        assertEquals("PENDING", delivery.getStatus());
        assertEquals(1, delivery.getAttempts());
        assertNotNull(delivery.getNextAttemptAt());

        webhookService.dispatchPendingWebhookDeliveries();

        assertEquals("SENT", delivery.getStatus());
        assertEquals(1, delivery.getAttempts());
        verify(webClient, times(2)).post();
        verify(requestBodySpec, times(2)).header("X-Webhook-Delivery-Id", deliveryId.toString());
        verify(paymentMetricsService).incrementWebhookFailed();
        verify(paymentMetricsService).incrementWebhookSent();
    }

    @Test
    void dispatchPendingWebhookDeliveryRetriesAfterFailureAndMovesToDeadLetterAtLimit() {
        WebhookDeliveryOutbox delivery = pendingDelivery(UUID.randomUUID(), 1, 2);
        when(webhookDeliveryOutboxRepository
            .findTop5ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(anyString(), any()))
            .thenReturn(java.util.List.of(delivery));
        when(webhookRepository.findById(1L)).thenReturn(java.util.Optional.of(testWebhook));
        when(webhookSignatureService.generateSignature(delivery.getPayload(), "test-secret"))
            .thenReturn("signature");
        stubWebClient();
        when(responseSpec.bodyToMono(String.class))
            .thenReturn(Mono.error(new RuntimeException("unavailable")));

        webhookService.dispatchPendingWebhookDeliveries();

        assertEquals("FAILED", delivery.getStatus());
        assertEquals(2, delivery.getAttempts());
        assertNotNull(delivery.getProcessedAt());
        verify(webhookDeadLetterRepository).save(any(WebhookDeadLetter.class));
        verify(paymentMetricsService).incrementWebhookFailed();
    }

    private WebhookDeliveryOutbox pendingDelivery(UUID id, int attempts, int maxAttempts) {
        return WebhookDeliveryOutbox.builder()
            .id(id)
            .webhookId(testWebhook.getId())
            .webhookName(testWebhook.getName())
            .webhookUrl(testWebhook.getUrl())
            .eventType(WebhookEventType.PAYMENT_COMPLETED.name())
            .paymentReferenceCode("REF-1")
            .payload("{\"referenceCode\":\"REF-1\"}")
            .attempts(attempts)
            .maxAttempts(maxAttempts)
            .timeoutSeconds(10)
            .retryDelayMs(0L)
            .nextAttemptAt(LocalDateTime.now().minusSeconds(1))
            .status("PENDING")
            .build();
    }

    private void stubWebClient() {
        when(webClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri(anyString())).thenReturn(requestBodySpec);
        when(requestBodySpec.header(anyString(), anyString())).thenReturn(requestBodySpec);
        doReturn(requestHeadersSpec).when(requestBodySpec).bodyValue(any());
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
    }
}
