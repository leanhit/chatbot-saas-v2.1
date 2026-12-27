package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.webhook.dto.WebhookRequest;
import com.chatbot.spokes.facebook.webhook.processor.FacebookEventProcessor;
import com.chatbot.core.kernel.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacebookWebhookKafkaFallbackTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void kafkaPublishFailureFallsBackToSynchronousProcessing() {
        FacebookKafkaProducer producer = mock(FacebookKafkaProducer.class);
        FacebookEventProcessor processor = mock(FacebookEventProcessor.class);
        FacebookMetricsService metrics = mock(FacebookMetricsService.class);
        when(producer.isEnabled()).thenReturn(true);
        doThrow(new IllegalStateException("broker unavailable"))
                .when(producer).send(anyString(), any());

        FacebookWebhookService service = service(producer, processor, metrics);
        service.handleWebhookEvent(request());

        verify(metrics).recordKafkaFallback();
        verify(processor).processEvent(any());
    }

    @Test
    void failedSynchronousFallbackPropagatesSoFacebookCanRetryWebhook() {
        FacebookKafkaProducer producer = mock(FacebookKafkaProducer.class);
        FacebookEventProcessor processor = mock(FacebookEventProcessor.class);
        FacebookMetricsService metrics = mock(FacebookMetricsService.class);
        when(producer.isEnabled()).thenReturn(true);
        doThrow(new IllegalStateException("broker unavailable"))
                .when(producer).send(anyString(), any());
        doThrow(new IllegalStateException("database unavailable"))
                .when(processor).processEvent(any());

        FacebookWebhookService service = service(producer, processor, metrics);

        assertThrows(IllegalStateException.class,
                () -> service.handleWebhookEvent(request()));

        verify(metrics).recordKafkaFallback();
        verify(processor).processEvent(any());
    }

    private FacebookWebhookService service(
            FacebookKafkaProducer producer,
            FacebookEventProcessor processor,
            FacebookMetricsService metrics) {
        FacebookConnection connection = new FacebookConnection();
        connection.setTenantId(10L);
        connection.setEnabled(true);
        FacebookConnectionRepository repository = mock(FacebookConnectionRepository.class);
        when(repository.findByPageIdForWebhook("page-1")).thenReturn(List.of(connection));
        return new FacebookWebhookService(producer, repository, processor, metrics);
    }

    private WebhookRequest request() {
        WebhookRequest request = new WebhookRequest();
        request.setObject("page");
        WebhookRequest.Entry entry = new WebhookRequest.Entry();
        entry.setId("page-1");

        WebhookRequest.Sender sender = new WebhookRequest.Sender();
        sender.setId("user-1");
        WebhookRequest.Recipient recipient = new WebhookRequest.Recipient();
        recipient.setId("page-1");
        WebhookRequest.Message message = new WebhookRequest.Message();
        message.setMid("mid-1");
        message.setText("hello");
        WebhookRequest.Messaging messaging = new WebhookRequest.Messaging();
        messaging.setSender(sender);
        messaging.setRecipient(recipient);
        messaging.setMessage(message);
        entry.setMessaging(List.of(messaging));
        request.setEntry(List.of(entry));
        return request;
    }
}
