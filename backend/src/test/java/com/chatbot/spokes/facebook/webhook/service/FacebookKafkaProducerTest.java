package com.chatbot.spokes.facebook.webhook.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacebookKafkaProducerTest {

    @Test
    @SuppressWarnings("unchecked")
    void waitsForKafkaBrokerAcknowledgement() {
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        CompletableFuture<SendResult<String, String>> acknowledgement =
                CompletableFuture.completedFuture(null);
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(acknowledgement);
        FacebookKafkaProducer producer =
                new FacebookKafkaProducer(kafkaTemplate, new ObjectMapper());
        ReflectionTestUtils.setField(producer, "sendTimeoutMs", 100L);

        producer.send("user-1", Map.of("event", "message"));

        verify(kafkaTemplate).send(any(ProducerRecord.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void brokerRejectionPropagatesToSynchronousFallback() {
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        CompletableFuture<SendResult<String, String>> failed = new CompletableFuture<>();
        failed.completeExceptionally(new IllegalStateException("broker unavailable"));
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(failed);
        FacebookKafkaProducer producer =
                new FacebookKafkaProducer(kafkaTemplate, new ObjectMapper());
        ReflectionTestUtils.setField(producer, "sendTimeoutMs", 100L);

        assertThrows(IllegalStateException.class,
                () -> producer.send("user-1", Map.of("event", "message")));
    }
}
