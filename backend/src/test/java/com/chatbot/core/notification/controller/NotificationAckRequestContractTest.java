package com.chatbot.core.notification.controller;

import com.chatbot.core.notification.dto.AcknowledgeAllNotificationsRequest;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.user.model.User;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

    @Mock
    private TenantPermissionValidator permissionValidator;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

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
    void acknowledgeAllScopesKeysToTenantAndUserAndLimitsBatchSize() {
        NotificationAckController controller = new NotificationAckController(redisTemplate, permissionValidator);

        assertEquals(200, controller.acknowledgeAll(
                new AcknowledgeAllNotificationsRequest(null)).getStatusCode().value());
        assertEquals(200, controller.acknowledgeAll(
                new AcknowledgeAllNotificationsRequest(List.of())).getStatusCode().value());
        verifyNoInteractions(redisTemplate);

        List<String> tooMany = IntStream.range(0, 101).mapToObj(i -> "id-" + i).toList();
        assertEquals(400, controller.acknowledgeAll(
                new AcknowledgeAllNotificationsRequest(tooMany)).getStatusCode().value());

        TenantContext.setTenantId(7L);
        User user = new User();
        user.setId(9L);
        user.setEmail("member@tenant.com");
        when(permissionValidator.getCurrentUser()).thenReturn(user);
        when(permissionValidator.isActiveMember(7L, "member@tenant.com")).thenReturn(true);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        assertEquals(200, controller.acknowledgeAll(
                new AcknowledgeAllNotificationsRequest(List.of("id-1", "id-2")))
                .getStatusCode().value());

        verify(valueOperations).set("notification:ack:tenant:7:user:9:id-1", "acked", Duration.ofHours(24));
        verify(valueOperations).set("notification:ack:tenant:7:user:9:id-2", "acked", Duration.ofHours(24));
    }

    @Test
    void acknowledgeRejectsNonActiveMember() {
        NotificationAckController controller = new NotificationAckController(redisTemplate, permissionValidator);
        TenantContext.setTenantId(7L);
        User user = new User();
        user.setId(9L);
        user.setEmail("outsider@x.com");
        when(permissionValidator.getCurrentUser()).thenReturn(user);
        when(permissionValidator.isActiveMember(7L, "outsider@x.com")).thenReturn(false);

        assertThrows(InsufficientPermissionException.class,
                () -> controller.acknowledgeNotification("id-1"));
        verifyNoInteractions(redisTemplate);
    }
}
