package com.chatbot.core.webchat.controller;

import com.chatbot.core.webchat.dto.WebChatMessageRequest;
import com.chatbot.core.webchat.dto.WebChatMessageResponse;
import com.chatbot.core.webchat.model.WebWidgetConnection;
import com.chatbot.core.webchat.service.WebChatService;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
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
public class WebChatController {

    private final WebChatService webChatService;

    /** Widget gọi khi load để lấy cấu hình + tin nhắn chào */
    @GetMapping("/{publicKey}/config")
    public ResponseEntity<ApiResponse<WebChatConfigResponse>> getConfig(@PathVariable String publicKey) {
        return webChatService.findConnectionByPublicKey(publicKey)
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()) && Boolean.TRUE.equals(c.getIsEnabled()))
                .map(c -> ResponseEntity.ok(ApiResponse.success(new WebChatConfigResponse(
                        c.getName(), c.getWelcomeMessage()))))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** Visitor gửi tin nhắn */
    @PostMapping("/{publicKey}/messages")
    public ResponseEntity<ApiResponse<String>> sendMessage(
            @PathVariable String publicKey,
            @Valid @RequestBody WebChatMessageRequest request) {
        WebWidgetConnection connection = webChatService.findConnectionByPublicKey(publicKey)
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()) && Boolean.TRUE.equals(c.getIsEnabled()))
                .orElse(null);
        if (connection == null) {
            return ResponseEntity.notFound().build();
        }
        webChatService.handleVisitorMessage(connection, request);
        return ResponseEntity.ok(ApiResponse.success("Message received"));
    }

    /** Widget polling tin nhắn mới (incremental theo sinceId) */
    @GetMapping("/{publicKey}/messages")
    public ResponseEntity<ApiResponse<List<WebChatMessageResponse>>> getMessages(
            @PathVariable String publicKey,
            @RequestParam String visitorId,
            @RequestParam(required = false) Long sinceId) {
        WebWidgetConnection connection = webChatService.findConnectionByPublicKey(publicKey)
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()) && Boolean.TRUE.equals(c.getIsEnabled()))
                .orElse(null);
        if (connection == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(ApiResponse.success(
                webChatService.getMessages(connection, visitorId, sinceId)));
    }

    public record WebChatConfigResponse(String name, String welcomeMessage) {}
}
