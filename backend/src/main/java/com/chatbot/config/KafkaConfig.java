package com.chatbot.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.RetryListener;
import org.springframework.util.backoff.FixedBackOff;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.util.HashMap;
import java.util.Map;

@Configuration
@ConditionalOnProperty(name = "kafka.enabled", havingValue = "true", matchIfMissing = false)
@EnableKafka
public class KafkaConfig {

    public static final String FACEBOOK_EVENT_TOPIC = "facebook-events";
    public static final String FACEBOOK_EVENT_DLT_TOPIC = FACEBOOK_EVENT_TOPIC + ".DLT";
    public static final String MINIO_EVENT_TOPIC = "minio-events";
    public static final String SPOKES_EVENT_TOPIC = "spokes-events";

    @Value("${KAFKA_BOOTSTRAP_SERVERS:${SPRING_KAFKA_BOOTSTRAP_SERVERS:${spring.kafka.bootstrap-servers:localhost:9092}}}")
    private String bootstrapServers;

    // ---------- Producer ----------
    @Bean
    public ProducerFactory<String, String> producerFactory() {
        Map<String, Object> config = new HashMap<>();
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        return new DefaultKafkaProducerFactory<>(config);
    }

    @Bean
    public KafkaTemplate<String, String> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }

    // ---------- Consumer ----------
    @Bean
    public DefaultKafkaConsumerFactory<String, String> consumerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(org.apache.kafka.clients.consumer.ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(org.apache.kafka.clients.consumer.ConsumerConfig.GROUP_ID_CONFIG, "facebook-consumer-group");
        props.put(org.apache.kafka.clients.consumer.ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(org.apache.kafka.clients.consumer.ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        return new DefaultKafkaConsumerFactory<>(props);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, String> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory());
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                new DeadLetterPublishingRecoverer(kafkaTemplate()),
                new FixedBackOff(2000L, 3)
        );
        errorHandler.addNotRetryableExceptions(
                IllegalArgumentException.class,
                org.springframework.messaging.converter.MessageConversionException.class,
                org.springframework.kafka.support.serializer.DeserializationException.class);
        factory.setCommonErrorHandler(errorHandler);
        
        return factory;
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> facebookKafkaListenerContainerFactory(
            DefaultErrorHandler facebookEventErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory());
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);

        factory.setCommonErrorHandler(facebookEventErrorHandler);
        return factory;
    }

    @Bean
    public RetryListener facebookDltMetricsRetryListener(FacebookMetricsService metrics) {
        return new RetryListener() {
            @Override
            public void failedDelivery(
                    ConsumerRecord<?, ?> record, Exception exception, int deliveryAttempt) {
            }

            @Override
            public void recovered(ConsumerRecord<?, ?> record, Exception exception) {
                if (FACEBOOK_EVENT_TOPIC.equals(record.topic())) {
                    metrics.recordInboundDeadLetter();
                }
            }
        };
    }

    @Bean
    public DefaultErrorHandler facebookEventErrorHandler(
            RetryListener facebookDltMetricsRetryListener) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate(),
                (record, exception) -> new TopicPartition(
                        FACEBOOK_EVENT_DLT_TOPIC, record.partition()));
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                recoverer, new FixedBackOff(2000L, 3));
        errorHandler.setRetryListeners(facebookDltMetricsRetryListener);
        return errorHandler;
    }

    // ---------- Topic Creation ----------
    @Bean
    public org.springframework.kafka.core.KafkaAdmin kafkaAdmin() {
        Map<String, Object> configs = new HashMap<>();
        configs.put(org.apache.kafka.clients.admin.AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        return new org.springframework.kafka.core.KafkaAdmin(configs);
    }

    @Bean
    public NewTopic facebookEventTopic() {
        return new NewTopic(FACEBOOK_EVENT_TOPIC, 3, (short) 1);
    }

    @Bean
    public NewTopic facebookEventDltTopic() {
        return new NewTopic(FACEBOOK_EVENT_DLT_TOPIC, 3, (short) 1);
    }
    
    @Bean
    public NewTopic minioEventTopic() {
        return new NewTopic(MINIO_EVENT_TOPIC, 3, (short) 1);
    }
    
    @Bean
    public NewTopic spokesEventTopic() {
        return new NewTopic(SPOKES_EVENT_TOPIC, 3, (short) 1);
    }
}
