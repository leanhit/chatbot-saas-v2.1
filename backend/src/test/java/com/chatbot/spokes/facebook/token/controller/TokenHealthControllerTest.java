package com.chatbot.spokes.facebook.token.controller;

import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.spokes.facebook.token.service.FacebookTokenManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TokenHealthControllerTest {

    private static final Long TENANT_ID = 34L;
    private static final String OWNER_EMAIL = "owner@example.test";
    private static final String SECRET_TOKEN = "secret-facebook-page-token";
    private MockMvc mockMvc;
    private FacebookTokenManager tokenManager;
    private TenantPermissionValidator permissionValidator;
    private TenantAccessGuard tenantAccessGuard;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(TENANT_ID);
        tokenManager = mock(FacebookTokenManager.class);
        permissionValidator = mock(TenantPermissionValidator.class);
        tenantAccessGuard = mock(TenantAccessGuard.class);
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER_EMAIL);
        when(tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                TENANT_ID, OWNER_EMAIL, "FACEBOOK_TOKEN_STATUS_READ")).thenReturn(true);
        when(tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                TENANT_ID, OWNER_EMAIL, "FACEBOOK_TOKEN_HEALTH_READ")).thenReturn(true);
        mockMvc = MockMvcBuilders.standaloneSetup(
                new TokenHealthController(tokenManager, permissionValidator, tenantAccessGuard)).build();
    }

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void ownerCanViewTenantScopedPageTokenStatus() throws Exception {
        when(tokenManager.getTokenStatus(TENANT_ID, "page-123"))
                .thenReturn(FacebookTokenManager.TokenStatus.VALID);

        mockMvc.perform(get("/api/facebook/tokens/status/{pageId}", "page-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageId").value("page-123"))
                .andExpect(jsonPath("$.data.status").value("VALID"));

        verify(tokenManager).getTokenStatus(TENANT_ID, "page-123");
    }

    @Test
    void ownerCanListPaginatedHealthForCurrentTenant() throws Exception {
        when(tokenManager.getTokenHealth(eq(TENANT_ID), any())).thenReturn(
                org.springframework.data.domain.Page.empty());

        mockMvc.perform(get("/api/facebook/tokens/status")
                        .param("page", "1")
                        .param("size", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());

        verify(tokenManager).getTokenHealth(eq(TENANT_ID), any());
    }

    @Test
    void nonOwnerCannotViewPageTokenStatus() throws Exception {
        when(tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                TENANT_ID, OWNER_EMAIL, "FACEBOOK_TOKEN_STATUS_READ")).thenReturn(false);

        mockMvc.perform(get("/api/facebook/tokens/status/{pageId}", "page-123"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(tokenManager);
    }

    @Test
    void tenantOwnerCannotForceRefresh() throws Exception {
        mockMvc.perform(post("/api/facebook/tokens/refresh/{pageId}", "page-123"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(tokenManager);
    }

    @Test
    void systemAdminCanForceRefreshWithoutExposingToken() throws Exception {
        when(tenantAccessGuard.allowAdminBreakGlass(
                TENANT_ID, OWNER_EMAIL, "FACEBOOK_TOKEN_REFRESH")).thenReturn(true);
        when(tokenManager.forceRefreshToken(TENANT_ID, "page-123")).thenReturn(true);

        mockMvc.perform(post("/api/facebook/tokens/refresh/{pageId}", "page-123"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(SECRET_TOKEN))));

        verify(tokenManager).forceRefreshToken(TENANT_ID, "page-123");
        verify(tenantAccessGuard).allowAdminBreakGlass(
                TENANT_ID, OWNER_EMAIL, "FACEBOOK_TOKEN_REFRESH");
    }

    @Test
    void validTokenDiagnosticIsSystemAdminOnlyAndDoesNotExposeTokenMetadata() throws Exception {
        when(tenantAccessGuard.allowAdminBreakGlass(
                TENANT_ID, OWNER_EMAIL, "FACEBOOK_TOKEN_READ")).thenReturn(true);
        when(tokenManager.getValidToken(TENANT_ID, "page-123")).thenReturn(SECRET_TOKEN);

        mockMvc.perform(get("/api/facebook/tokens/valid/{pageId}", "page-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageId").value("page-123"))
                .andExpect(jsonPath("$.data.token").value("***MASKED***"))
                .andExpect(jsonPath("$.data.tokenLength").doesNotExist())
                .andExpect(content().string(not(containsString(SECRET_TOKEN))));
    }
}
