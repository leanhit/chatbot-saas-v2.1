package com.chatbot.core.notification.controller;

import com.chatbot.core.notification.dto.AcknowledgeAllNotificationsRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationAckRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Test
    void acknowledgeAllRequestKeepsNotificationIdsListAndOptionalEmptyState() throws Exception {
        AcknowledgeAllNotificationsRequest request = objectMapper.readValue(
                "{\"notificationIds\":[\"id-1\",\"id-2\"],\"ignored\":true}",
                AcknowledgeAllNotificationsRequest.class);
        AcknowledgeAllNotificationsRequest emptyList = objectMapper.readValue(
                "{\"notificationIds\":[]}", AcknowledgeAllNotificationsRequest.class);
        AcknowledgeAllNotificationsRequest missing = objectMapper.readValue(
                "{}", AcknowledgeAllNotificationsRequest.class);

        assertEquals(List.of("id-1", "id-2"), request.notificationIds());
        assertEquals(List.of(), emptyList.notificationIds());
        assertNull(missing.notificationIds());
    }

    @Test
    void acknowledgeAllKeepsEmptyBehaviorAndAcksEachProvidedId() {
        NotificationAckController controller = new NotificationAckController(redisTemplate);

        assertEquals(200, controller.acknowledgeAll(
                new AcknowledgeAllNotificationsRequest(null)).getStatusCode().value());
        assertEquals(200, controller.acknowledgeAll(
                new AcknowledgeAllNotificationsRequest(List.of())).getStatusCode().value());
        verifyNoInteractions(redisTemplate);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        assertEquals(200, controller.acknowledgeAll(
                new AcknowledgeAllNotificationsRequest(List.of("id-1", "id-2")))
                .getStatusCode().value());

        verify(valueOperations).set("notification:ack:id-1", "acked", Duration.ofHours(24));
        verify(valueOperations).set("notification:ack:id-2", "acked", Duration.ofHours(24));
    }
}
