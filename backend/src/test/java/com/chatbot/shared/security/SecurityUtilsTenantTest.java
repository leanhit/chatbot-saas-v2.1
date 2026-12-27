package com.chatbot.core.kernel.security;

import com.chatbot.core.kernel.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SecurityUtilsTenantTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        TenantContext.clear();
    }

    @Test
    void readsTenantIdFromTenantContextWithoutReflection() {
        TenantContext.setTenantId(42L);
        assertEquals(42L, SecurityUtils.getCurrentTenantId().orElseThrow());
    }

    @Test
    void readsTenantIdFromTenantAwarePrincipal() {
        var principal = new TenantAwarePrincipal() {
            @Override
            public Long getTenantId() {
                return 77L;
            }
        };
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null,
                        java.util.List.of(() -> "ROLE_USER")));

        assertEquals(77L, SecurityUtils.getCurrentTenantId().orElseThrow());
    }
}
