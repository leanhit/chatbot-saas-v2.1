package com.chatbot.core.penny.service;

import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.penny.dto.PennyBotRequest;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.penny.model.PennyBotType;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.core.tenant.service.PackageLimitValidationService;
import com.chatbot.core.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PennyBotServiceBreakGlassTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void createBotRoutesAdminBypassThroughTenantAccessGuardUsingTargetTenant() {
        String adminEmail = "admin@platform.test";
        String tenantKey = "tenant-target-key";
        Long targetTenantId = 77L;

        PennyBotRepository pennyBotRepository = mock(PennyBotRepository.class);
        TenantRepository tenantRepository = mock(TenantRepository.class);
        TenantAccessGuard tenantAccessGuard = mock(TenantAccessGuard.class);
        Tenant tenant = new Tenant();
        tenant.setId(targetTenantId);
        tenant.setTenantKey(tenantKey);

        when(tenantRepository.findByTenantKey(tenantKey)).thenReturn(Optional.of(tenant));
        when(tenantRepository.findById(targetTenantId)).thenReturn(Optional.of(tenant));
        when(tenantAccessGuard.allowAdminBreakGlass(targetTenantId, adminEmail, "PENNY_BOT_CREATE"))
                .thenReturn(true);
        when(pennyBotRepository.findByTenantIdAndIsActiveTrue(targetTenantId)).thenReturn(List.of());
        when(pennyBotRepository.save(any(PennyBot.class))).thenAnswer(inv -> {
            PennyBot bot = inv.getArgument(0);
            if (bot.getId() == null) {
                bot.setId(UUID.randomUUID());
            }
            return bot;
        });

        PennyBotService service = new PennyBotService(
                pennyBotRepository,
                tenantRepository,
                mock(UserRepository.class),
                mock(TenantMemberRepository.class),
                mock(PackageLimitValidationService.class),
                tenantAccessGuard);

        PennyBotRequest request = new PennyBotRequest(
                "Support Bot",
                PennyBotType.SUPPORT,
                tenantKey,
                "owner@tenant.test",
                "penny-001",
                "desc");

        var response = service.createBot(adminEmail, request);

        assertEquals(tenantKey, response.tenantKey());
        verify(tenantAccessGuard).allowAdminBreakGlass(targetTenantId, adminEmail, "PENNY_BOT_CREATE");
    }
}
