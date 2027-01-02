package com.chatbot.config;

import com.chatbot.core.kernel.security.WebSocketOriginPolicy;
import com.chatbot.core.message.store.takeover.websocket.TakeoverWebSocketHandler;
import com.chatbot.core.message.store.takeover.websocket.WebSocketAuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class TakeoverWebSocketConfig implements WebSocketConfigurer {

    private final TakeoverWebSocketHandler handler;
    private final WebSocketAuthInterceptor authInterceptor;
    private final WebSocketOriginPolicy originPolicy;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws/takeover")
                .addInterceptors(authInterceptor)
                .setAllowedOriginPatterns(originPolicy.allowedPatterns());
                //.withSockJS();
    }
}