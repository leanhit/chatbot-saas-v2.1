package com.chatbot.core.webchat.controller;

import com.chatbot.core.webchat.dto.WebChatMessageRequest;
import com.chatbot.core.webchat.dto.WebChatMessageResponse;
import com.chatbot.core.webchat.model.WebWidgetConnection;
import com.chatbot.core.webchat.service.WebChatService;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Public endpoints cho web chat widget nhúng trên website khách hàng.
 * Không yêu cầu authentication — định danh bằng publicKey của widget.
 */
@RestController
@RequestMapping("/api/webchat/public")
@RequiredArgsConstructor
@Slf4j
@Validated
public class WebChatController {

    private final WebChatService webChatService;

    @Value("${rate.limit.trust-proxy-headers:false}")
    private boolean trustProxyHeaders;

    /** Widget gọi khi load để lấy cấu hình + tin nhắn chào */
    @GetMapping("/{publicKey}/config")
    public ResponseEntity<ApiResponse<WebChatConfigResponse>> getConfig(
            @PathVariable String publicKey, HttpServletRequest httpRequest) {
        return webChatService.findConnectionByPublicKey(publicKey)
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()) && Boolean.TRUE.equals(c.getIsEnabled()))
                .filter(c -> isOriginAllowed(c, httpRequest))
                .map(c -> ResponseEntity.ok(ApiResponse.success(new WebChatConfigResponse(
                        c.getName(), c.getWelcomeMessage()))))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** Visitor gửi tin nhắn */
    @PostMapping("/{publicKey}/messages")
    public ResponseEntity<ApiResponse<String>> sendMessage(
            @PathVariable String publicKey,
            @Valid @RequestBody WebChatMessageRequest request,
            HttpServletRequest httpRequest) {
        WebWidgetConnection connection = findAllowedConnection(publicKey, httpRequest);
        if (connection == null) {
            return ResponseEntity.notFound().build();
        }
        webChatService.checkIpRateLimit(connection.getId(), resolveClientIp(httpRequest));
        webChatService.handleVisitorMessage(connection, request);
        return ResponseEntity.ok(ApiResponse.success("Message received"));
    }

    /** Widget polling tin nhắn mới (incremental theo sinceId) */
    @GetMapping("/{publicKey}/messages")
    public ResponseEntity<ApiResponse<List<WebChatMessageResponse>>> getMessages(
            @PathVariable String publicKey,
            @RequestParam @NotBlank @Size(max = 100) String visitorId,
            @RequestParam(required = false) Long sinceId,
            HttpServletRequest httpRequest) {
        WebWidgetConnection connection = findAllowedConnection(publicKey, httpRequest);
        if (connection == null) {
            return ResponseEntity.notFound().build();
        }
        webChatService.checkIpRateLimit(connection.getId(), resolveClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(
                webChatService.getMessages(connection, visitorId, sinceId)));
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (trustProxyHeaders) {
            String xForwardedFor = request.getHeader("X-Forwarded-For");
            if (xForwardedFor != null && !xForwardedFor.isBlank()) {
                return xForwardedFor.split(",")[0].trim();
            }
            String xRealIp = request.getHeader("X-Real-IP");
            if (xRealIp != null && !xRealIp.isBlank()) {
                return xRealIp.trim();
            }
        }
        return request.getRemoteAddr();
    }

    private WebWidgetConnection findAllowedConnection(String publicKey, HttpServletRequest httpRequest) {
        return webChatService.findConnectionByPublicKey(publicKey)
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()) && Boolean.TRUE.equals(c.getIsEnabled()))
                .filter(c -> isOriginAllowed(c, httpRequest))
                .orElse(null);
    }

    private boolean isOriginAllowed(WebWidgetConnection connection, HttpServletRequest httpRequest) {
        boolean allowed = webChatService.isOriginAllowed(
                connection,
                httpRequest.getHeader("Origin"),
                httpRequest.getHeader("Referer"));
        if (!allowed) {
            log.warn("🚫 [WebChat] Origin rejected for widget {}", connection.getPublicKey());
        }
        return allowed;
    }

    public record WebChatConfigResponse(String name, String welcomeMessage) {}
}
