package com.chatbot.core.penny.controller;

import com.chatbot.core.penny.dto.PennyBotChatRequest;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.penny.model.PennyBotType;
import com.chatbot.core.penny.rules.BotRuleManager;
import com.chatbot.core.penny.rules.ResponseTemplateManager;
import com.chatbot.core.penny.security.PennyRateLimiter;
import com.chatbot.core.penny.service.PennyBotApiKeyService;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PennyBotControllerPublicSecurityTest {

    private PennyBotManager pennyBotManager;
    private TenantPermissionValidator permissionValidator;
    private BotRuleManager botRuleManager;
    private ResponseTemplateManager templateManager;
    private PennyBotApiKeyService apiKeyService;
    private PennyRateLimiter rateLimiter;
    private PennyBotController controller;

    @BeforeEach
    void setUp() {
        pennyBotManager = mock(PennyBotManager.class);
        permissionValidator = mock(TenantPermissionValidator.class);
        botRuleManager = mock(BotRuleManager.class);
        templateManager = mock(ResponseTemplateManager.class);
        apiKeyService = mock(PennyBotApiKeyService.class);
        rateLimiter = mock(PennyRateLimiter.class);
        controller = new PennyBotController(
                pennyBotManager, permissionValidator, botRuleManager, templateManager, apiKeyService, rateLimiter);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private PennyBot sampleBot(UUID botId, Long tenantId, String ownerId) {
        return PennyBot.builder()
                .id(botId)
                .tenantId(tenantId)
                .ownerId(ownerId)
                .botName("Bot")
                .botType(PennyBotType.SUPPORT)
                .isActive(true)
                .isEnabled(true)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void getBotByIdAndChatWithBotUseTenantScopedGetBot() {
        UUID botId = UUID.randomUUID();
        TenantContext.setTenantId(1L);
        PennyBot bot = sampleBot(botId, 1L, "owner@test");
        when(pennyBotManager.getBot(botId)).thenReturn(bot);
        when(pennyBotManager.processMessage(botId, "hi", "owner@test", false)).thenReturn("hello");
        Principal principal = () -> "owner@test";

        controller.getBotById(botId.toString());
        controller.chatWithBot(botId.toString(), new PennyBotChatRequest("hi", "false"), principal);

        verify(pennyBotManager, times(2)).getBot(botId);
        verify(pennyBotManager, never()).getBotForPublic(any());
    }

    @Test
    void chatWithBotPublicRejectsInvalidKeyBeforeTouchingTenantContext() {
        UUID botId = UUID.randomUUID();
        TenantContext.setTenantId(99L);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.10");
        when(rateLimiter.allowPublic("203.0.113.10")).thenReturn(true);
        when(apiKeyService.hasActiveKeys(botId)).thenReturn(true);
        when(apiKeyService.resolveValidPublicKeyTenantId(botId, "bad")).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () -> controller.chatWithBotPublic(
                botId.toString(), new PennyBotChatRequest("hi", null), "bad", request));

        assertEquals(99L, TenantContext.getTenantId());
        verify(pennyBotManager, never()).getBotForPublic(any());
        verify(pennyBotManager, never()).processMessage(any(), any(), any(), anyBoolean());
    }

    @Test
    void chatWithBotPublicRestoresPreviousTenantContextOnSuccessAndMismatch() {
        UUID botId = UUID.randomUUID();
        TenantContext.setTenantId(77L);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.11");
        PennyBot bot = sampleBot(botId, 2L, "owner@test");
        when(rateLimiter.allowPublic("203.0.113.11")).thenReturn(true);
        when(apiKeyService.hasActiveKeys(botId)).thenReturn(true);
        when(apiKeyService.resolveValidPublicKeyTenantId(botId, "good-key")).thenReturn(Optional.of(2L));
        when(pennyBotManager.getBotForPublic(botId)).thenAnswer(inv -> {
            TenantContext.setTenantId(2L);
            return bot;
        });
        when(pennyBotManager.processMessage(botId, "hi", "public", false)).thenReturn("ok");

        var response = controller.chatWithBotPublic(
                botId.toString(), new PennyBotChatRequest("hi", null), "good-key", request);
        assertEquals(200, response.getStatusCode().value());
        assertEquals(77L, TenantContext.getTenantId());

        when(apiKeyService.resolveValidPublicKeyTenantId(botId, "mismatch-key")).thenReturn(Optional.of(3L));
        assertThrows(AccessDeniedException.class, () -> controller.chatWithBotPublic(
                botId.toString(), new PennyBotChatRequest("hi", null), "mismatch-key", request));
        assertEquals(77L, TenantContext.getTenantId());
    }
}
