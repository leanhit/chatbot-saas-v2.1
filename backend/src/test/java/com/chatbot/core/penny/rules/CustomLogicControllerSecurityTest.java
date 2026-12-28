package com.chatbot.core.penny.rules;

import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.penny.rules.dto.BotpressImportRequest;
import com.chatbot.core.penny.rules.dto.DiffCustomLogicRequest;
import com.chatbot.core.penny.rules.dto.ImportCustomLogicRequest;
import com.chatbot.core.penny.rules.dto.ToggleCustomLogicRequest;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.Principal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class CustomLogicControllerSecurityTest {

    private CustomLogicEngine customLogicEngine;
    private BotRuleManager botRuleManager;
    private ResponseTemplateManager templateManager;
    private ImportExportChangelogRepository changelogRepository;
    private TenantPermissionValidator permissionValidator;
    private PennyBotRepository pennyBotRepository;
    private CustomLogicController controller;

    @BeforeEach
    void setUp() {
        customLogicEngine = mock(CustomLogicEngine.class);
        botRuleManager = mock(BotRuleManager.class);
        templateManager = mock(ResponseTemplateManager.class);
        changelogRepository = mock(ImportExportChangelogRepository.class);
        permissionValidator = mock(TenantPermissionValidator.class);
        pennyBotRepository = mock(PennyBotRepository.class);
        controller = new CustomLogicController(
                customLogicEngine, botRuleManager, templateManager, changelogRepository,
                new ObjectMapper(), permissionValidator, pennyBotRepository);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void readEndpointsRequireActiveTenantMembership() {
        UUID botId = UUID.randomUUID();
        TenantContext.setTenantId(1L);
        when(permissionValidator.getCurrentUserEmail()).thenReturn("outsider@test");
        when(permissionValidator.isActiveMember(1L, "outsider@test")).thenReturn(false);

        assertThrows(InsufficientPermissionException.class, () -> controller.getCustomLogicOverview(botId.toString()));
        assertThrows(InsufficientPermissionException.class, () -> controller.getDetailedStatistics(botId.toString()));
        assertThrows(InsufficientPermissionException.class, () -> controller.testCustomLogic(botId.toString(), Map.of()));
        assertThrows(InsufficientPermissionException.class, () -> controller.exportCustomLogic(botId.toString(), () -> "outsider@test"));
        assertThrows(InsufficientPermissionException.class, () -> controller.exportTemplatesToCSV(botId.toString()));
        assertThrows(InsufficientPermissionException.class, () -> controller.getChangelog(botId.toString()));
        assertThrows(InsufficientPermissionException.class, () -> controller.validateImport(botId.toString(), new ImportCustomLogicRequest()));
        assertThrows(InsufficientPermissionException.class, () -> controller.diffExports(botId.toString(), new DiffCustomLogicRequest(Map.of(), Map.of())));

        verifyNoInteractions(pennyBotRepository, customLogicEngine, botRuleManager, templateManager, changelogRepository);
    }

    @Test
    void allEndpointsRejectForeignTenantBot() {
        UUID foreignBotId = UUID.randomUUID();
        TenantContext.setTenantId(1L);
        Principal principal = () -> "owner@tenant1.test";
        when(permissionValidator.getCurrentUserEmail()).thenReturn("owner@tenant1.test");
        when(permissionValidator.isActiveMember(1L, "owner@tenant1.test")).thenReturn(true);
        when(permissionValidator.isOwnerOrEditor(1L, "owner@tenant1.test")).thenReturn(true);
        when(pennyBotRepository.findByIdAndTenantId(foreignBotId, 1L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> controller.getCustomLogicOverview(foreignBotId.toString()));
        assertThrows(IllegalArgumentException.class, () -> controller.getDetailedStatistics(foreignBotId.toString()));
        assertThrows(IllegalArgumentException.class, () -> controller.toggleCustomLogic(foreignBotId.toString(), new ToggleCustomLogicRequest(true), principal));
        assertThrows(IllegalArgumentException.class, () -> controller.testCustomLogic(foreignBotId.toString(), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> controller.exportCustomLogic(foreignBotId.toString(), principal));
        assertThrows(IllegalArgumentException.class, () -> controller.importCustomLogic(foreignBotId.toString(), new ImportCustomLogicRequest(), principal));
        assertThrows(IllegalArgumentException.class, () -> controller.importFromBotpress(foreignBotId.toString(), new BotpressImportRequest(), principal));
        assertThrows(IllegalArgumentException.class, () -> controller.exportTemplatesToCSV(foreignBotId.toString()));
        assertThrows(IllegalArgumentException.class, () -> controller.getChangelog(foreignBotId.toString()));

        verifyNoInteractions(customLogicEngine, botRuleManager, templateManager, changelogRepository);
    }
}
