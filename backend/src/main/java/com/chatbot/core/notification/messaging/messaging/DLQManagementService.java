package com.chatbot.core.notification.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.stereotype.Service;
import com.rabbitmq.client.GetResponse;
import com.rabbitmq.client.Channel;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Service for managing Dead Letter Queues (DLQ)
 * Provides monitoring, inspection, and replay capabilities for failed messages
 */
@Service
@ConditionalOnClass(RabbitTemplate.class)
@Slf4j
public class DLQManagementService {

    private final Optional<RabbitTemplate> rabbitTemplate;
    private final Optional<AmqpAdmin> amqpAdmin;
    private final ObjectMapper objectMapper;
    private final Map<String, String> dlqToQueue;

    public DLQManagementService(
            Optional<RabbitTemplate> rabbitTemplate,
            Optional<AmqpAdmin> amqpAdmin,
            ObjectMapper objectMapper,
            @Value("${rabbitmq.queue.default:chatbot.queue.default}") String defaultQueue,
            @Value("${rabbitmq.queue.high-priority:chatbot.queue.high-priority}") String highPriorityQueue,
            @Value("${rabbitmq.queue.low-priority:chatbot.queue.low-priority}") String lowPriorityQueue,
            @Value("${rabbitmq.queue.email:chatbot.queue.email}") String emailQueue,
            @Value("${rabbitmq.queue.sms:chatbot.queue.sms}") String smsQueue,
            @Value("${rabbitmq.queue.notification:chatbot.queue.notification}") String notificationQueue,
            @Value("${rabbitmq.queue.report:chatbot.queue.report}") String reportQueue,
            @Value("${rabbitmq.queue.cleanup:chatbot.queue.cleanup}") String cleanupQueue) {
        this.rabbitTemplate = rabbitTemplate;
        this.amqpAdmin = amqpAdmin;
        this.objectMapper = objectMapper;
        this.dlqToQueue = Map.of(
                defaultQueue + ".dlq", defaultQueue,
                highPriorityQueue + ".dlq", highPriorityQueue,
                lowPriorityQueue + ".dlq", lowPriorityQueue,
                emailQueue + ".dlq", emailQueue,
                smsQueue + ".dlq", smsQueue,
                notificationQueue + ".dlq", notificationQueue,
                reportQueue + ".dlq", reportQueue,
                cleanupQueue + ".dlq", cleanupQueue);
    }

    /**
     * Get DLQ statistics for all queues
     */
    public Map<String, Object> getDLQStatistics() {
        Map<String, Object> stats = new HashMap<>();
        if (amqpAdmin.isEmpty()) {
            return Map.of("error", "AmqpAdmin is unavailable (RabbitMQ disabled)");
        }
        
        for (String queueName : dlqToQueue.keySet()) {
            try {
                QueueInformation queueInfo = amqpAdmin.get().getQueueInfo(queueName);
                if (queueInfo != null) {
                    Map<String, Object> queueStats = new HashMap<>();
                    queueStats.put("messageCount", queueInfo.getMessageCount());
                    queueStats.put("consumerCount", queueInfo.getConsumerCount());
                    stats.put(queueName, queueStats);
                }
            } catch (Exception e) {
                log.warn("Failed to get stats for queue {}: {}", queueName, e.getMessage());
                stats.put(queueName, Map.of("error", "Queue statistics unavailable"));
            }
        }

        return stats;
    }

    /**
     * Inspect messages in a specific DLQ without consuming them
     */
    public Map<String, Object> inspectDLQ(String queueName, int maxMessages) {
        requireDlqQueue(queueName);
        if (maxMessages < 1 || maxMessages > 100) {
            throw new IllegalArgumentException("maxMessages must be between 1 and 100");
        }
        if (rabbitTemplate.isEmpty()) {
            throw new IllegalStateException("RabbitMQ is unavailable");
        }
        return rabbitTemplate.get().execute(channel -> inspectWithoutAcknowledging(channel, queueName, maxMessages));
    }

    /**
     * Replay a specific message from DLQ to the original queue
     */
    public boolean replayMessage(String dlqName, String originalQueue, String messageId) {
        requireReplayPair(dlqName, originalQueue);
        if (rabbitTemplate.isEmpty()) {
            log.warn("RabbitTemplate unavailable. Cannot replay message {}", messageId);
            return false;
        }
        Message message = null;
        boolean replayed = false;
        try {
            log.info("Replaying message {} from {} to {}", messageId, dlqName, originalQueue);
            
            // Find and remove the specific message from DLQ
            message = findAndRemoveMessage(dlqName, messageId);
            if (message == null) {
                log.warn("Message {} not found in {}", messageId, dlqName);
                return false;
            }
            
            // Remove DLQ headers to prevent re-routing to DLQ
            MessageBuilder builder = MessageBuilder.fromMessage(message);
            builder.removeHeader("x-death");
            
            // Send to original queue
            rabbitTemplate.get().send(originalQueue, builder.build());
            replayed = true;
            
            log.info("Successfully replayed message {} to {}", messageId, originalQueue);
            return true;
            
        } catch (Exception e) {
            log.error("Error replaying message {}: {}", messageId, e.getMessage(), e);
            if (message != null && !replayed) {
                try {
                    rabbitTemplate.get().send(dlqName, message);
                } catch (Exception restoreException) {
                    log.error("Failed to restore message {} to {}", messageId, dlqName, restoreException);
                }
            }
            return false;
        }
    }

    /**
     * Replay all messages from a DLQ to the original queue
     */
    public Map<String, Object> replayAllMessages(String dlqName, String originalQueue) {
        requireReplayPair(dlqName, originalQueue);
        Map<String, Object> result = new HashMap<>();
        if (rabbitTemplate.isEmpty()) {
            result.put("error", "RabbitTemplate is unavailable (RabbitMQ disabled)");
            result.put("status", "failed");
            return result;
        }
        int successCount = 0;
        int failCount = 0;
        
        try {
            log.info("Replaying all messages from {} to {}", dlqName, originalQueue);
            RabbitTemplate template = rabbitTemplate.get();
            
            Message message;
            while ((message = template.receive(dlqName)) != null) {
                try {
                    // Remove DLQ headers
                    MessageBuilder builder = MessageBuilder.fromMessage(message);
                    builder.removeHeader("x-death");
                    
                    // Send to original queue
                    template.send(originalQueue, builder.build());
                    successCount++;
                    
                } catch (Exception e) {
                    log.error("Failed to replay message: {}", e.getMessage());
                    failCount++;
                    // Re-queue failed message back to DLQ
                    template.send(dlqName, message);
                }
            }
            
            result.put("dlqName", dlqName);
            result.put("originalQueue", originalQueue);
            result.put("successCount", successCount);
            result.put("failCount", failCount);
            result.put("status", "completed");
            
            log.info("Replay completed: {} successful, {} failed", successCount, failCount);
            
        } catch (Exception e) {
            log.error("Error replaying messages from {}: {}", dlqName, e.getMessage(), e);
            result.put("error", "Failed to replay messages");
            result.put("status", "failed");
        }
        
        return result;
    }

    /**
     * Delete a specific message from DLQ
     */
    public boolean deleteMessage(String dlqName, String messageId) {
        requireDlqQueue(dlqName);
        try {
            Message message = findAndRemoveMessage(dlqName, messageId);
            if (message != null) {
                log.info("Deleted message {} from {}", messageId, dlqName);
                return true;
            }
            return false;
        } catch (Exception e) {
            log.error("Error deleting message {}: {}", messageId, e.getMessage(), e);
            return false;
        }
    }

    /**
     * Clear all messages from a DLQ
     */
    public boolean clearDLQ(String dlqName) {
        requireDlqQueue(dlqName);
        if (rabbitTemplate.isEmpty()) {
            return false;
        }
        try {
            log.info("Clearing all messages from {}", dlqName);
            RabbitTemplate template = rabbitTemplate.get();

            int count = 0;
            while (template.receive(dlqName) != null) {
                count++;
            }

            log.info("Cleared {} messages from {}", count, dlqName);
            return true;

        } catch (Exception e) {
            log.error("Error clearing DLQ {}: {}", dlqName, e.getMessage(), e);
            return false;
        }
    }

    /**
     * Helper method to find and remove a specific message by ID
     */
    private Message findAndRemoveMessage(String queueName, String messageId) {
        if (rabbitTemplate.isEmpty()) {
            return null;
        }
        RabbitTemplate template = rabbitTemplate.get();
        return template.execute(channel -> {
            java.util.List<Long> unmatchedDeliveryTags = new java.util.ArrayList<>();
            Message matched = null;
            long matchedDeliveryTag = 0;
            try {
                for (int i = 0; i < 1000; i++) {
                    GetResponse response = channel.basicGet(queueName, false);
                    if (response == null) {
                        break;
                    }
                    long deliveryTag = response.getEnvelope().getDeliveryTag();
                    String candidateId = response.getProps().getMessageId();
                    if (matched == null && messageId.equals(candidateId)) {
                        matched = new Message(response.getBody(), toMessageProperties(response));
                        matchedDeliveryTag = deliveryTag;
                        break;
                    } else {
                        unmatchedDeliveryTags.add(deliveryTag);
                    }
                }
            } finally {
                for (Long deliveryTag : unmatchedDeliveryTags) {
                    channel.basicNack(deliveryTag, false, true);
                }
            }
            if (matchedDeliveryTag != 0) {
                channel.basicAck(matchedDeliveryTag, false);
            }
            return matched;
        });
    }

    private MessageProperties toMessageProperties(GetResponse response) {
        var source = response.getProps();
        MessageProperties properties = new MessageProperties();
        properties.setMessageId(source.getMessageId());
        properties.setContentType(source.getContentType());
        properties.setContentEncoding(source.getContentEncoding());
        properties.setCorrelationId(source.getCorrelationId());
        properties.setReplyTo(source.getReplyTo());
        properties.setExpiration(source.getExpiration());
        properties.setPriority(source.getPriority());
        properties.setTimestamp(source.getTimestamp());
        properties.setType(source.getType());
        properties.setAppId(source.getAppId());
        properties.setUserId(source.getUserId());
        properties.setHeaders(source.getHeaders() == null ? new HashMap<>() : source.getHeaders());
        if (source.getDeliveryMode() != null) {
            properties.setDeliveryMode(source.getDeliveryMode() == 2
                    ? MessageDeliveryMode.PERSISTENT
                    : MessageDeliveryMode.NON_PERSISTENT);
        }
        properties.setReceivedExchange(response.getEnvelope().getExchange());
        properties.setReceivedRoutingKey(response.getEnvelope().getRoutingKey());
        properties.setRedelivered(response.getEnvelope().isRedeliver());
        return properties;
    }

    private Map<String, Object> inspectWithoutAcknowledging(Channel channel, String queueName, int maxMessages)
            throws Exception {
        Map<String, Object> result = new HashMap<>();
        java.util.List<Map<String, Object>> messages = new java.util.ArrayList<>();
        long lastDeliveryTag = 0;
        try {
            for (int i = 0; i < maxMessages; i++) {
                GetResponse response = channel.basicGet(queueName, false);
                if (response == null) {
                    break;
                }
                lastDeliveryTag = response.getEnvelope().getDeliveryTag();
                messages.add(parseMessage(response));
            }
        } finally {
            if (lastDeliveryTag != 0) {
                channel.basicNack(lastDeliveryTag, true, true);
            }
        }
        result.put("queueName", queueName);
        result.put("messageCount", messages.size());
        result.put("messages", messages);
        return result;
    }

    private Map<String, Object> parseMessage(GetResponse response) {
        Map<String, Object> info = new HashMap<>();
        info.put("messageId", response.getProps().getMessageId());
        info.put("timestamp", response.getProps().getTimestamp());
        info.put("contentType", response.getProps().getContentType());
        Map<String, Object> headers = response.getProps().getHeaders();
        if (headers != null && headers.containsKey("x-death")) {
            info.put("deathHeaders", headers.get("x-death"));
        }
        String body = new String(response.getBody(), StandardCharsets.UTF_8);
        info.put("body", body);
        if (body.startsWith("{") || body.startsWith("[")) {
            try {
                info.put("parsedBody", objectMapper.readValue(body, Object.class));
            } catch (java.io.IOException e) {
                info.put("parseError", "Message body is not valid JSON");
            }
        }
        return info;
    }

    private void requireDlqQueue(String queueName) {
        if (!dlqToQueue.containsKey(queueName)) {
            throw new IllegalArgumentException("Unsupported dead-letter queue");
        }
    }

    private void requireReplayPair(String dlqName, String originalQueue) {
        requireDlqQueue(dlqName);
        if (!dlqToQueue.get(dlqName).equals(originalQueue)) {
            throw new IllegalArgumentException("DLQ can only replay to its configured source queue");
        }
    }
}
