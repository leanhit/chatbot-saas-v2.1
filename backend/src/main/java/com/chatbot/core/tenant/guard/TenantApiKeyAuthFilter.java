package com.chatbot.core.tenant.guard;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.model.TenantApiKey;
import com.chatbot.core.tenant.model.TenantStatus;
import com.chatbot.core.tenant.repository.TenantApiKeyRepository;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.service.TenantApiKeyService;
import com.chatbot.shared.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Authenticates tenant API keys (X-API-Key header) for the /api/tenant-api/** surface.
 * Sets TenantContext so downstream tenant-scoped repositories work unchanged.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TenantApiKeyAuthFilter extends OncePerRequestFilter {

    private final TenantApiKeyRepository apiKeyRepository;
    private final TenantRepository tenantRepository;
    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/tenant-api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String rawKey = request.getHeader("X-API-Key");
        if (rawKey == null || rawKey.isBlank()) {
            sendUnauthorized(request, response, "Missing X-API-Key header");
            return;
        }

        TenantApiKey key = apiKeyRepository.findByKeyHash(TenantApiKeyService.hashKey(rawKey.trim()))
                .orElse(null);
        if (key == null || !key.isValid()) {
            sendUnauthorized(request, response, "Invalid or expired API key");
            return;
        }
        boolean tenantActive = tenantRepository.findById(key.getTenantId())
                .filter(tenant -> tenant.getStatus() == TenantStatus.ACTIVE && !tenant.isDeleted())
                .isPresent();
        if (!tenantActive) {
            sendUnauthorized(request, response, "Tenant is not active");
            return;
        }

        String previousTenantKey = TenantContext.getCurrentTenant();
        Long previousTenantId = TenantContext.getTenantId();
        TenantContext.setTenantId(key.getTenantId());
        request.setAttribute("tenantApiKeyId", key.getId());
        request.setAttribute("tenantApiKeyRole", key.getRole());

        try {
            apiKeyRepository.incrementUsage(key.getId());
        } catch (Exception e) {
            log.warn("Failed to record API key usage for key id {}: {}", key.getId(), e.getMessage());
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
            if (previousTenantKey != null) {
                TenantContext.setCurrentTenant(previousTenantKey);
            }
            if (previousTenantId != null) {
                TenantContext.setTenantId(previousTenantId);
            }
        }
    }

    private void sendUnauthorized(HttpServletRequest request, HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ErrorResponse error = ErrorResponse.fromUnauthorized(message);
        error.setPath(request.getRequestURI());
        objectMapper.writeValue(response.getWriter(), error);
    }
}
