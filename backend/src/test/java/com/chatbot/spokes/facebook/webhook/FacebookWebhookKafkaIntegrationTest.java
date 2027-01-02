package com.chatbot.spokes.facebook.webhook;

import com.chatbot.core.message.store.takeover.service.TakeoverService;
import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.service.AIEscalationService;
import com.chatbot.core.message.store.service.ConversationEndWorkflow;
import com.chatbot.core.message.store.service.ConversationService;
import com.chatbot.core.message.store.service.ErrorWorkflow;
import com.chatbot.core.message.store.service.MessageService;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.kernel.messaging.KafkaTopics;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import com.chatbot.spokes.facebook.outbound.repository.FacebookOutboundMessageRepository;
import com.chatbot.spokes.facebook.outbound.service.FacebookMessagingWindowPolicy;
import com.chatbot.spokes.facebook.outbound.service.FacebookOutboundClaimService;
import com.chatbot.spokes.facebook.outbound.service.FacebookOutboundService;
import com.chatbot.spokes.facebook.token.service.FacebookTokenManager;
import com.chatbot.spokes.facebook.webhook.consumer.FacebookEventConsumer;
import com.chatbot.spokes.facebook.webhook.controller.FacebookWebhookController;
import com.chatbot.spokes.facebook.webhook.processor.FacebookEventProcessor;
import com.chatbot.spokes.facebook.webhook.repository.FacebookInboundDedupRepository;
import com.chatbot.spokes.facebook.webhook.service.FacebookKafkaProducer;
import com.chatbot.spokes.facebook.webhook.service.FacebookWebhookService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Profile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import org.mockito.ArgumentCaptor;

@SpringJUnitConfig(FacebookWebhookKafkaIntegrationTest.KafkaTestConfiguration.class)
@ActiveProfiles("facebook-kafka-test")
@EmbeddedKafka(
        partitions = 3,
        topics = KafkaTopics.FACEBOOK_EVENT_TOPIC,
        bootstrapServersProperty = "spring.kafka.bootstrap-servers")
@TestPropertySource(properties = {
        "facebook.app.secret=facebook-kafka-test-secret",
        "facebook.webhook.signature-check.enabled=true"
})
class FacebookWebhookKafkaIntegrationTest {

    private static final long TENANT_ID = 731_004L;
    private static final String PAGE_ID = "page-kafka-test";
    private static final String USER_ID = "user-kafka-test";
    private static final String RAW_PAYLOAD = """
            {"object":"page","entry":[{"id":"page-kafka-test","messaging":[{"sender":{"id":"user-kafka-test"},"recipient":{"id":"page-kafka-test"},"timestamp":1700000000000,"message":{"mid":"mid-kafka-test","text":"Hello"}}]}]}
            """;

    @Autowired
    private FacebookWebhookController controller;

    @Autowired
    private FacebookConnectionRepository connectionRepository;

    @Autowired
    private FacebookInboundDedupRepository inboundDedupRepository;

    @Autowired
    private ConversationService conversationService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private PennyBotManager pennyBotManager;

    @Autowired
    private FacebookOutboundMessageRepository outboundRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private SimpleMeterRegistry meterRegistry;

    @Autowired
    private GraphApiCapture graphApiCapture;

    @Test
    void signedWebhookFlowsThroughProcessorToGraphClient() throws Exception {
        UUID connectionId = UUID.randomUUID();
        UUID botId = UUID.randomUUID();
        CountDownLatch dedupProcessed = new CountDownLatch(1);
        FacebookConnection connection = new FacebookConnection();
        connection.setId(connectionId);
        connection.setTenantId(TENANT_ID);
        connection.setPageId(PAGE_ID);
        connection.setBotId(botId.toString());
        connection.setOwnerId("owner-kafka-test");
        connection.setPageAccessToken("test-page-access-token");
        connection.setEnabled(true);
        connection.setActive(true);
        when(connectionRepository.findByPageIdForWebhook(PAGE_ID))
                .thenReturn(List.of(connection));
        when(connectionRepository.findByTenantIdAndPageId(TENANT_ID, PAGE_ID))
                .thenReturn(Optional.of(connection));
        when(connectionRepository.findById(connectionId))
                .thenReturn(Optional.of(connection));

        when(inboundDedupRepository.claimForProcessing(
                any(UUID.class), eq(TENANT_ID), eq(PAGE_ID), eq("mid-kafka-test"),
                any(UUID.class), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(1);
        when(inboundDedupRepository.markProcessed(
                eq(TENANT_ID), eq(PAGE_ID), eq("mid-kafka-test"),
                any(UUID.class), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    dedupProcessed.countDown();
                    return 1;
                });

        Conversation conversation = Conversation.builder()
                .id(731004L)
                .connectionId(connectionId)
                .externalUserId(USER_ID)
                .isTakenOverByAgent(false)
                .build();
        when(conversationService.findByConnectionIdAndExternalUserId(connectionId, USER_ID))
                .thenReturn(Optional.empty());
        when(conversationService.findOrCreate(connectionId, USER_ID, Channel.FACEBOOK))
                .thenReturn(conversation);

        AtomicLong messageId = new AtomicLong();
        when(messageService.saveMessage(
                anyLong(), eq("user"), eq("Hello"), eq("TEXT"), anyMap()))
                .thenAnswer(invocation -> Message.builder().id(messageId.incrementAndGet()).build());
        when(messageService.saveMessage(
                anyLong(), eq("bot"), eq("Hello from test bot"), eq("TEXT"), isNull()))
                .thenAnswer(invocation -> Message.builder().id(messageId.incrementAndGet()).build());
        when(pennyBotManager.processMessage(
                botId, "Hello", USER_ID, connection.getOwnerId(), false))
                .thenReturn("Hello from test bot");

        when(outboundRepository.findByTenantIdAndIdempotencyKey(eq(TENANT_ID), anyString()))
                .thenReturn(Optional.empty());
        when(outboundRepository.save(any(FacebookOutboundMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(outboundRepository.claimPendingMessage(
                any(UUID.class), any(LocalDateTime.class)))
                .thenReturn(1);
        when(messageRepository.findLastUserMessageAt(
                TENANT_ID, connectionId, USER_ID, Channel.FACEBOOK))
                .thenReturn(LocalDateTime.now().minusMinutes(1));

        graphApiCapture.reset();

        assertEquals(200, controller.handleWebhookEvent(
                sign(RAW_PAYLOAD), null, RAW_PAYLOAD).getStatusCode().value());
        assertTrue(dedupProcessed.await(10, TimeUnit.SECONDS),
                "Kafka consumer did not complete Facebook event processing");

        verify(pennyBotManager).processMessage(
                botId, "Hello", USER_ID, connection.getOwnerId(), false);
        verify(messageService).saveMessage(
                anyLong(), eq("user"), eq("Hello"), eq("TEXT"), anyMap());
        verify(messageService).saveMessage(
                anyLong(), eq("bot"), eq("Hello from test bot"), eq("TEXT"), isNull());
        verify(inboundDedupRepository).markProcessed(
                eq(TENANT_ID), eq(PAGE_ID), eq("mid-kafka-test"),
                any(UUID.class), any(LocalDateTime.class));

        ClientRequest graphRequest = graphApiCapture.request.get();
        assertNotNull(graphRequest);
        assertEquals("POST", graphRequest.method().name());
        assertEquals("/v18.0/me/messages", graphRequest.url().getPath());
        assertEquals("Bearer test-page-access-token",
                graphRequest.headers().getFirst(HttpHeaders.AUTHORIZATION));

        ArgumentCaptor<FacebookOutboundMessage> outboundCaptor =
                ArgumentCaptor.forClass(FacebookOutboundMessage.class);
        verify(outboundRepository, times(2)).save(outboundCaptor.capture());
        FacebookOutboundMessage sentMessage = outboundCaptor.getAllValues().get(1);
        assertEquals(FacebookOutboundMessage.Status.SENT, sentMessage.getStatus());
        assertEquals("graph-message-kafka-test", sentMessage.getProviderMessageId());
        assertEquals(0.0, meterRegistry.counter("facebook.webhook.kafka.fallbacks").count());
    }

    private static String sign(String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(
                "facebook-kafka-test-secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(
                mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    @TestConfiguration
    @Profile("facebook-kafka-test")
    @EnableKafka
    static class KafkaTestConfiguration {

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        ProducerFactory<String, String> producerFactory(EmbeddedKafkaBroker broker) {
            Map<String, Object> properties = KafkaTestUtils.producerProps(broker);
            properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
            properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
            return new DefaultKafkaProducerFactory<>(properties);
        }

        @Bean
        KafkaTemplate<String, String> kafkaTemplate(
                ProducerFactory<String, String> producerFactory) {
            return new KafkaTemplate<>(producerFactory);
        }

        @Bean
        ConsumerFactory<String, String> consumerFactory(EmbeddedKafkaBroker broker) {
            Map<String, Object> properties =
                    KafkaTestUtils.consumerProps("facebook-kafka-test", "false", broker);
            properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
            properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
            return new DefaultKafkaConsumerFactory<>(properties);
        }

        @Bean
        ConcurrentKafkaListenerContainerFactory<String, String>
        facebookKafkaListenerContainerFactory(ConsumerFactory<String, String> consumerFactory) {
            ConcurrentKafkaListenerContainerFactory<String, String> factory =
                    new ConcurrentKafkaListenerContainerFactory<>();
            factory.setConsumerFactory(consumerFactory);
            return factory;
        }

        @Bean
        FacebookConnectionRepository connectionRepository() {
            return mock(FacebookConnectionRepository.class);
        }

        @Bean
        FacebookInboundDedupRepository inboundDedupRepository() {
            return mock(FacebookInboundDedupRepository.class);
        }

        @Bean
        ConversationService conversationService() {
            return mock(ConversationService.class);
        }

        @Bean
        MessageService messageService() {
            return mock(MessageService.class);
        }

        @Bean
        PennyBotManager pennyBotManager() {
            return mock(PennyBotManager.class);
        }

        @Bean
        TakeoverService takeoverService() {
            return mock(TakeoverService.class);
        }

        @Bean
        AIEscalationService aiEscalationService() {
            return mock(AIEscalationService.class);
        }

        @Bean
        ErrorWorkflow errorWorkflow() {
            return mock(ErrorWorkflow.class);
        }

        @Bean
        ConversationEndWorkflow conversationEndWorkflow() {
            return mock(ConversationEndWorkflow.class);
        }

        @Bean
        FacebookOutboundMessageRepository outboundRepository() {
            return mock(FacebookOutboundMessageRepository.class);
        }

        @Bean
        MessageRepository messageRepository() {
            return mock(MessageRepository.class);
        }

        @Bean
        FacebookMessagingWindowPolicy messagingWindowPolicy() {
            return new FacebookMessagingWindowPolicy();
        }

        @Bean
        FacebookErrorHandler facebookErrorHandler() {
            return new FacebookErrorHandler();
        }

        @Bean
        FacebookTokenManager facebookTokenManager() {
            return mock(FacebookTokenManager.class);
        }

        @Bean
        GraphApiCapture graphApiCapture() {
            return new GraphApiCapture();
        }

        @Bean
        WebClient webClient(GraphApiCapture graphApiCapture) {
            return WebClient.builder().exchangeFunction(request -> {
                graphApiCapture.request.set(request);
                return Mono.just(ClientResponse.create(HttpStatus.OK)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .body("{\"message_id\":\"graph-message-kafka-test\"}")
                        .build());
            }).build();
        }

        @Bean
        FacebookOutboundService facebookOutboundService(
                FacebookOutboundMessageRepository outboundRepository,
                FacebookConnectionRepository connectionRepository,
                MessageRepository messageRepository,
                FacebookMetricsService metricsService,
                WebClient webClient,
                ObjectMapper objectMapper,
                FacebookMessagingWindowPolicy messagingWindowPolicy,
                FacebookErrorHandler facebookErrorHandler,
                FacebookTokenManager facebookTokenManager) {
            return new FacebookOutboundService(
                    outboundRepository, connectionRepository, messageRepository,
                    metricsService, webClient, objectMapper, messagingWindowPolicy,
                    facebookErrorHandler, facebookTokenManager,
                    new FacebookOutboundClaimService(outboundRepository));
        }

        @Bean
        FacebookEventProcessor eventProcessor(
                FacebookConnectionRepository connectionRepository,
                FacebookMetricsService metricsService,
                PennyBotManager pennyBotManager,
                FacebookOutboundService outboundService,
                ConversationService conversationService,
                MessageService messageService,
                TakeoverService takeoverService,
                AIEscalationService aiEscalationService,
                ErrorWorkflow errorWorkflow,
                ConversationEndWorkflow conversationEndWorkflow,
                FacebookInboundDedupRepository inboundDedupRepository,
                MessageRepository messageRepository) {
            return new FacebookEventProcessor(
                    connectionRepository, metricsService, pennyBotManager, outboundService,
                    conversationService, messageService, takeoverService, aiEscalationService,
                    errorWorkflow, conversationEndWorkflow, inboundDedupRepository, messageRepository);
        }

        @Bean
        SimpleMeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }

        @Bean
        FacebookMetricsService metricsService(MeterRegistry meterRegistry) {
            return new FacebookMetricsService(meterRegistry);
        }

        @Bean
        FacebookKafkaProducer facebookKafkaProducer(
                KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
            return new FacebookKafkaProducer(kafkaTemplate, objectMapper);
        }

        @Bean
        FacebookWebhookService facebookWebhookService(
                FacebookKafkaProducer producer,
                FacebookConnectionRepository repository,
                FacebookEventProcessor processor,
                FacebookMetricsService metrics) {
            return new FacebookWebhookService(producer, repository, processor, metrics);
        }

        @Bean
        FacebookWebhookController facebookWebhookController(
                FacebookWebhookService service, ObjectMapper objectMapper) {
            return new FacebookWebhookController(service, objectMapper);
        }

        @Bean
        FacebookEventConsumer facebookEventConsumer(
                FacebookEventProcessor processor, ObjectMapper objectMapper) {
            return new FacebookEventConsumer(processor, objectMapper);
        }
    }

    private static class GraphApiCapture {
        private final AtomicReference<ClientRequest> request = new AtomicReference<>();

        private void reset() {
            request.set(null);
        }
    }
}
