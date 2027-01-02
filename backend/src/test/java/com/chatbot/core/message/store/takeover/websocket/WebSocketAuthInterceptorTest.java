package com.chatbot.core.message.store.takeover.websocket;

import com.chatbot.core.kernel.security.WebSocketOriginPolicy;
import com.chatbot.core.identity.security.CustomUserDetails;
import com.chatbot.core.identity.service.AuthService;
import com.chatbot.core.identity.service.JwtService;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.tenant.service.TenantService;
import com.chatbot.core.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.socket.WebSocketHandler;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WebSocketAuthInterceptorTest {

    @Test
    void rejectsUserWhoIsNotActiveMemberOfRequestedTenant() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        AuthService authService = mock(AuthService.class);
        TenantService tenantService = mock(TenantService.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        WebSocketOriginPolicy originPolicy = mock(WebSocketOriginPolicy.class);

        User user = new User();
        user.setId(10L);
        user.setEmail("user@a.com");
        CustomUserDetails details = mock(CustomUserDetails.class);
        when(details.getUser()).thenReturn(user);

        when(originPolicy.allows("http://localhost:3003")).thenReturn(true);
        when(jwtService.extractEmail("jwt")).thenReturn("user@a.com");
        when(authService.loadUserByUsername("user@a.com")).thenReturn(details);
        when(jwtService.validateToken("jwt", details)).thenReturn(true);
        when(tenantService.getTenantIdByKey("tenant-b")).thenReturn(2L);
        when(permissionValidator.isActiveMember(2L, "user@a.com")).thenReturn(false);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Origin", "http://localhost:3003");
        req.setParameter("token", "jwt");
        req.setParameter("tenantKey", "tenant-b");

        WebSocketAuthInterceptor interceptor = new WebSocketAuthInterceptor(
                jwtService, authService, tenantService, permissionValidator, originPolicy);
        Map<String, Object> attrs = new HashMap<>();

        assertFalse(interceptor.beforeHandshake(
                new ServletServerHttpRequest(req), mock(ServerHttpResponse.class), mock(WebSocketHandler.class), attrs));
        assertNull(attrs.get("tenantId"));
    }

    @Test
    void acceptsActiveMemberAndPopulatesTenantId() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        AuthService authService = mock(AuthService.class);
        TenantService tenantService = mock(TenantService.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        WebSocketOriginPolicy originPolicy = mock(WebSocketOriginPolicy.class);

        User user = new User();
        user.setId(10L);
        user.setEmail("user@a.com");
        CustomUserDetails details = mock(CustomUserDetails.class);
        when(details.getUser()).thenReturn(user);

        when(originPolicy.allows("http://localhost:3003")).thenReturn(true);
        when(jwtService.extractEmail("jwt")).thenReturn("user@a.com");
        when(authService.loadUserByUsername("user@a.com")).thenReturn(details);
        when(jwtService.validateToken("jwt", details)).thenReturn(true);
        when(tenantService.getTenantIdByKey("tenant-a")).thenReturn(1L);
        when(permissionValidator.isActiveMember(1L, "user@a.com")).thenReturn(true);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Origin", "http://localhost:3003");
        req.setParameter("token", "jwt");
        req.setParameter("tenantKey", "tenant-a");

        WebSocketAuthInterceptor interceptor = new WebSocketAuthInterceptor(
                jwtService, authService, tenantService, permissionValidator, originPolicy);
        Map<String, Object> attrs = new HashMap<>();

        assertTrue(interceptor.beforeHandshake(
                new ServletServerHttpRequest(req), mock(ServerHttpResponse.class), mock(WebSocketHandler.class), attrs));
        assertEquals(1L, attrs.get("tenantId"));
    }
}
