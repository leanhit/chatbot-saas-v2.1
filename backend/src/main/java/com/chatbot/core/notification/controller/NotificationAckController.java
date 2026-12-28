package com.chatbot.core.notification.controller;

import com.chatbot.core.notification.dto.AcknowledgeAllNotificationsRequest;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.user.model.User;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;

/**
 * REST controller for notification acknowledgment
 * Implements Phase 1.2: Notification acknowledgment
 *
 * Uses Redis to track acknowledged notification IDs (TTL: 24h), scoped by tenant and user.
 * Notifications are ephemeral (WebSocket-based), so ack state lives in Redis.
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Slf4j
public class NotificationAckController {

    private final RedisTemplate<String, String> redisTemplate;
    private final TenantPermissionValidator permissionValidator;

    private static final String ACK_PREFIX = "notification:ack:";
    private static final Duration ACK_TTL = Duration.ofHours(24);
    private static final int MAX_BATCH_SIZE = 100;
    private static final int MAX_ID_LENGTH = 128;

    private String scopedKey(String notificationId) {
        Long tenantId = TenantContext.getTenantId();
        User user = permissionValidator.getCurrentUser();
        if (tenantId == null || user == null || user.getId() == null || user.getEmail() == null
                || !permissionValidator.isActiveMember(tenantId, user.getEmail())) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Active tenant membership required to access notification acknowledgements");
        }
        validateNotificationId(notificationId);
        return ACK_PREFIX + "tenant:" + tenantId + ":user:" + user.getId() + ":" + notificationId;
    }

    private void validateNotificationId(String notificationId) {
        if (notificationId == null || notificationId.isBlank() || notificationId.length() > MAX_ID_LENGTH) {
            throw new IllegalArgumentException("Invalid notification ID");
        }
    }

    /**
     * Acknowledge a specific notification by ID.
     * Stores ack state in Redis with 24h TTL.
     *
     * POST /api/notifications/{notificationId}/ack
     *
     * @param notificationId  Client-side generated notification ID
     * @return 200 OK with acknowledgment confirmation
     */
    @PostMapping("/{notificationId}/ack")
    public ResponseEntity<ApiResponse<Map<String, Object>>> acknowledgeNotification(
            @PathVariable String notificationId) {
        String redisKey = scopedKey(notificationId);
        redisTemplate.opsForValue().set(redisKey, "acked", ACK_TTL);

        log.debug("Acknowledged notification: {}", notificationId);
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "status", "acknowledged",
            "notificationId", notificationId
        )));
    }

    /**
     * Acknowledge multiple notifications at once.
     * POST /api/notifications/ack-all
     *
     * @param body JSON body: { "notificationIds": ["id1", "id2", ...] }
     * @return 200 OK with count of acknowledged notifications
     */
    @PostMapping("/ack-all")
    public ResponseEntity<ApiResponse<Map<String, Object>>> acknowledgeAll(
            @RequestBody AcknowledgeAllNotificationsRequest body) {
        java.util.List<String> notificationIds = body.notificationIds();

        if (notificationIds == null || notificationIds.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.success(Map.of("status", "ok", "acknowledged", 0)));
        }
        if (notificationIds.size() > MAX_BATCH_SIZE) {
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Too many notification IDs (max " + MAX_BATCH_SIZE + ")"));
        }

        int count = 0;
        for (String id : notificationIds) {
            String redisKey = scopedKey(id);
            redisTemplate.opsForValue().set(redisKey, "acked", ACK_TTL);
            count++;
        }

        log.debug("Acknowledged {} notifications in bulk", count);
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "status", "acknowledged",
            "acknowledged", count
        )));
    }

    /**
     * Check if a specific notification has been acknowledged.
     * GET /api/notifications/{notificationId}/ack
     *
     * @param notificationId The notification ID to check
     * @return 200 OK with acknowledged: true/false
     */
    @GetMapping("/{notificationId}/ack")
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkAcknowledgement(
            @PathVariable String notificationId) {
        String redisKey = scopedKey(notificationId);
        Boolean exists = redisTemplate.hasKey(redisKey);
        boolean acknowledged = Boolean.TRUE.equals(exists);

        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "notificationId", notificationId,
            "acknowledged", acknowledged
        )));
    }
}
