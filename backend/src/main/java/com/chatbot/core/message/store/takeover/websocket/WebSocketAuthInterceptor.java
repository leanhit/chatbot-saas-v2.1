package com.chatbot.core.message.store.takeover.websocket;

import com.chatbot.core.identity.security.CustomUserDetails;
import com.chatbot.core.identity.service.AuthService;
import com.chatbot.core.identity.service.JwtService;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.tenant.service.TenantService;
import com.chatbot.core.kernel.security.WebSocketOriginPolicy;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * WebSocketAuthInterceptor - Validates JWT token from WebSocket handshake query parameters.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketAuthInterceptor implements HandshakeInterceptor {

    private final JwtService jwtService;
    private final AuthService authService;
    private final TenantService tenantService;
    private final TenantPermissionValidator tenantPermissionValidator;
    private final WebSocketOriginPolicy originPolicy;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) throws Exception {
        if (request instanceof ServletServerHttpRequest) {
            ServletServerHttpRequest servletRequest = (ServletServerHttpRequest) request;
            HttpServletRequest httpServletRequest = servletRequest.getServletRequest();

            String origin = httpServletRequest.getHeader("Origin");
            if (!originPolicy.allows(origin)) {
                log.warn("❌ [WebSocket Handshake] Origin not allowed: {}", origin);
                return false;
            }
            
            String token = httpServletRequest.getParameter("token");
            String tenantKey = httpServletRequest.getParameter("tenantKey");

            if (token == null || token.trim().isEmpty()) {
                log.warn("❌ [WebSocket Handshake] Missing token in request parameters");
                return false;
            }

            try {
                String email = jwtService.extractEmail(token);
                if (email != null) {
                    CustomUserDetails userDetails = (CustomUserDetails) authService.loadUserByUsername(email);
                    if (jwtService.validateToken(token, userDetails)) {
                        attributes.put("email", email);
                        attributes.put("userId", userDetails.getUser().getId());
                        attributes.put("fullName", userDetails.getUser().getProfile() != null ? 
                            userDetails.getUser().getProfile().getFullName() : email);
                        
                        if (tenantKey == null || tenantKey.trim().isEmpty()) {
                            log.warn("❌ [WebSocket Handshake] Missing tenant context");
                            return false;
                        }
                        Long tenantId = tenantService.getTenantIdByKey(tenantKey);
                        if (tenantId == null) {
                            log.warn("❌ [WebSocket Handshake] Tenant not found for key: {}", tenantKey);
                            return false;
                        }
                        if (!tenantPermissionValidator.isActiveMember(tenantId, email)) {
                            log.warn("🚨 [WebSocket Handshake] User {} is not an active member of tenant {} (ID: {})",
                                    email, tenantKey, tenantId);
                            return false;
                        }
                        attributes.put("tenantId", tenantId);
                        log.info("✅ [WebSocket Handshake] Authenticated user {} (ID: {}) for tenant {} (ID: {})",
                                email, userDetails.getUser().getId(), tenantKey, tenantId);
                        return true;
                    }
                }
            } catch (Exception e) {
                log.error("❌ [WebSocket Handshake] Authentication failed: {}", e.getMessage());
            }
        }
        return false;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // No-op
    }
}
