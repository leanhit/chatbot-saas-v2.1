package com.chatbot.core.penny.service;

import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.penny.dto.PennyBotRequest;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.penny.model.PennyBotType;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.penny.port.PennyChatbotLimitPort;
import com.chatbot.core.penny.port.PennyTenantAccessPort;
import com.chatbot.core.penny.port.PennyTenantDirectoryPort;
import com.chatbot.core.kernel.tenant.TenantContext;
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
        PennyTenantDirectoryPort tenantDirectoryPort = mock(PennyTenantDirectoryPort.class);
        PennyTenantAccessPort tenantAccessPort = mock(PennyTenantAccessPort.class);

        when(tenantDirectoryPort.findTenantIdByKey(tenantKey)).thenReturn(Optional.of(targetTenantId));
        when(tenantDirectoryPort.findTenantKeyById(targetTenantId)).thenReturn(Optional.of(tenantKey));
        when(tenantAccessPort.allowAdminBreakGlass(targetTenantId, adminEmail, "PENNY_BOT_CREATE"))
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
                tenantDirectoryPort,
                mock(UserRepository.class),
                mock(TenantMemberRepository.class),
                mock(PennyChatbotLimitPort.class),
                tenantAccessPort);

        PennyBotRequest request = new PennyBotRequest(
                "Support Bot",
                PennyBotType.SUPPORT,
                tenantKey,
                "owner@tenant.test",
                "penny-001",
                "desc");

        var response = service.createBot(adminEmail, request);

        assertEquals(tenantKey, response.tenantKey());
        verify(tenantAccessPort).allowAdminBreakGlass(targetTenantId, adminEmail, "PENNY_BOT_CREATE");
    }
}
