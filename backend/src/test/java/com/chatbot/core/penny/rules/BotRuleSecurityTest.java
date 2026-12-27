package com.chatbot.core.penny.rules;

import com.chatbot.core.penny.context.ConversationContext;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.penny.rules.dto.CreateBotRuleRequest;
import com.chatbot.core.penny.rules.dto.UpdateBotRuleRequest;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.reactive.function.client.WebClient;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BotRuleSecurityTest {

    private BotRuleRepository botRuleRepository;
    private ResponseTemplateRepository responseTemplateRepository;
    private BotWebhookDeadLetterRepository deadLetterRepository;
    private WebClient webClient;
    private BotRuleManager botRuleManager;

    private TenantPermissionValidator permissionValidator;
    private PennyBotRepository pennyBotRepository;
    private BotRuleController controller;

    @BeforeEach
    void setUp() {
        botRuleRepository = mock(BotRuleRepository.class);
        responseTemplateRepository = mock(ResponseTemplateRepository.class);
        deadLetterRepository = mock(BotWebhookDeadLetterRepository.class);
        webClient = mock(WebClient.class);
        botRuleManager = new BotRuleManager(
                botRuleRepository, responseTemplateRepository, deadLetterRepository, new ObjectMapper(), webClient);

        permissionValidator = mock(TenantPermissionValidator.class);
        pennyBotRepository = mock(PennyBotRepository.class);
        controller = new BotRuleController(botRuleManager, permissionValidator, pennyBotRepository);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void validateWebhookUrlBlocksInternalAndNonHttpSchemes() {
        assertThrows(IllegalArgumentException.class, () -> botRuleManager.validateWebhookUrl("http://127.0.0.1:8080/internal"));
        assertThrows(IllegalArgumentException.class, () -> botRuleManager.validateWebhookUrl("http://169.254.169.254/latest/meta-data"));
        assertThrows(IllegalArgumentException.class, () -> botRuleManager.validateWebhookUrl("http://[::1]/secret"));
        assertThrows(IllegalArgumentException.class, () -> botRuleManager.validateWebhookUrl("http://10.0.0.1/admin"));
        assertThrows(IllegalArgumentException.class, () -> botRuleManager.validateWebhookUrl("file:///etc/passwd"));
    }

    @Test
    void webhookRuleTargetingLoopbackIsBlockedWithoutHttpCall() {
        UUID botId = UUID.randomUUID();
        BotRule rule = BotRule.builder()
                .id(UUID.randomUUID())
                .botId(botId)
                .name("SSRF Webhook")
                .triggerType(BotRule.TriggerType.INTENT)
                .triggerValue("ping")
                .ruleType(BotRule.RuleType.WEBHOOK)
                .action("{\"url\":\"http://127.0.0.1:8080/actuator/env\",\"errorResponse\":\"blocked\"}")
                .condition("{}")
                .isActive(true)
                .priority(1)
                .executionCount(0L)
                .createdBy("owner")
                .build();
        when(botRuleRepository.findByBotIdAndIsActiveTrueOrderByPriorityDesc(botId)).thenReturn(List.of(rule));

        BotRuleManager.RuleEvaluationResult result = botRuleManager.evaluateRules(
                botId, "ping", "ping", ConversationContext.builder().userId("u").botId(botId.toString()).build());

        assertTrue(result.isMatched());
        assertEquals("blocked", result.getResponse());
        verifyNoInteractions(webClient, deadLetterRepository);
    }

    @Test
    void scriptRuleBlocksTypeAccessAndOversizedScripts() {
        UUID botId = UUID.randomUUID();
        BotRule typeAccessRule = BotRule.builder()
                .id(UUID.randomUUID())
                .botId(botId)
                .name("Type Access")
                .triggerType(BotRule.TriggerType.INTENT)
                .triggerValue("hack")
                .ruleType(BotRule.RuleType.SCRIPT)
                .action("{\"script\":\"T(java.lang.Runtime).getRuntime().exec('id')\",\"errorResponse\":\"denied\"}")
                .condition("{}")
                .isActive(true)
                .priority(1)
                .executionCount(0L)
                .createdBy("owner")
                .build();
        when(botRuleRepository.findByBotIdAndIsActiveTrueOrderByPriorityDesc(botId)).thenReturn(List.of(typeAccessRule));

        BotRuleManager.RuleEvaluationResult typeResult = botRuleManager.evaluateRules(
                botId, "hack", "hack", ConversationContext.builder().userId("u").botId(botId.toString()).build());
        assertEquals("denied", typeResult.getResponse());

        String longScript = "'" + "a".repeat(600) + "'";
        BotRule longRule = BotRule.builder()
                .id(UUID.randomUUID())
                .botId(botId)
                .name("Long Script")
                .triggerType(BotRule.TriggerType.INTENT)
                .triggerValue("big")
                .ruleType(BotRule.RuleType.SCRIPT)
                .action("{\"script\":\"" + longScript + "\",\"errorResponse\":\"too-long\"}")
                .condition("{}")
                .isActive(true)
                .priority(1)
                .executionCount(0L)
                .createdBy("owner")
                .build();
        when(botRuleRepository.findByBotIdAndIsActiveTrueOrderByPriorityDesc(botId)).thenReturn(List.of(longRule));

        BotRuleManager.RuleEvaluationResult longResult = botRuleManager.evaluateRules(
                botId, "big", "big", ConversationContext.builder().userId("u").botId(botId.toString()).build());
        assertEquals("too-long", longResult.getResponse());
    }

    @Test
    void matchesTriggerHandlesNullAndUnsafeRegexSafely() {
        BotRule keywordRule = BotRule.builder()
                .triggerType(BotRule.TriggerType.KEYWORD)
                .triggerValue(null)
                .build();
        assertFalse(keywordRule.matchesTrigger(null, "hello", null));

        BotRule oversizedRegex = BotRule.builder()
                .triggerType(BotRule.TriggerType.REGEX)
                .triggerValue("a".repeat(201))
                .build();
        assertFalse(oversizedRegex.matchesTrigger(null, "a".repeat(201), null));

        BotRule invalidRegex = BotRule.builder()
                .triggerType(BotRule.TriggerType.REGEX)
                .triggerValue("[unclosed")
                .build();
        assertFalse(invalidRegex.matchesTrigger(null, "hello", null));
    }

    @Test
    void controllerRejectsCrossTenantCreateUpdateDeleteAndImport() {
        Long tenantA = 10L;
        UUID foreignBotId = UUID.randomUUID();
        UUID ruleId = UUID.randomUUID();
        TenantContext.setTenantId(tenantA);
        Principal principal = () -> "owner@tenant-a.test";
        when(permissionValidator.isOwnerOrEditor(tenantA, "owner@tenant-a.test")).thenReturn(true);
        when(pennyBotRepository.findByIdAndTenantId(foreignBotId, tenantA)).thenReturn(Optional.empty());

        CreateBotRuleRequest createReq = new CreateBotRuleRequest(
                "r", "d", "{}", "{\"text\":\"hi\"}", BotRule.RuleType.RESPONSE, BotRule.TriggerType.INTENT, "hi", 1);
        assertThrows(IllegalArgumentException.class,
                () -> controller.createRule(foreignBotId.toString(), createReq, principal));

        UpdateBotRuleRequest updateReq = new UpdateBotRuleRequest("r2", "d", "{}", "{\"text\":\"hi\"}", 1, true);
        assertThrows(IllegalArgumentException.class,
                () -> controller.updateRule(foreignBotId.toString(), ruleId.toString(), updateReq, principal));

        assertThrows(IllegalArgumentException.class,
                () -> controller.deleteRule(foreignBotId.toString(), ruleId.toString(), principal));

        MockMultipartFile csv = new MockMultipartFile(
                "file", "rules.csv", "text/csv", "name,description,ruleType\nr1,d1,RESPONSE\n".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class,
                () -> controller.importRulesFromCSV(foreignBotId.toString(), csv, principal));

        verifyNoInteractions(botRuleRepository);
    }

    @Test
    void updateRuleForBotAndDeleteRuleForBotScopeByBotId() {
        UUID botId = UUID.randomUUID();
        UUID foreignRuleId = UUID.randomUUID();
        when(botRuleRepository.findByIdAndBotId(foreignRuleId, botId)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> botRuleManager.updateRuleForBot(botId, foreignRuleId, "n", "d", "{}", "{}", 1, true, "u"));
        assertFalse(botRuleManager.deleteRuleForBot(botId, foreignRuleId, "u"));
        verify(botRuleRepository, never()).save(any());
    }
}
