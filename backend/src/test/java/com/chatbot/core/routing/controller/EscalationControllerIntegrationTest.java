package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.model.*;
import com.chatbot.core.routing.service.IntelligentEscalationService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class EscalationControllerIntegrationTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private LocalValidatorFactoryBean validator;

    @Mock
    private IntelligentEscalationService escalationService;

    @Mock
    private TenantPermissionValidator permissionValidator;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        TenantContext.setTenantId(1L);
        when(permissionValidator.getCurrentUserEmail()).thenReturn("admin@tenant1.test");
        when(permissionValidator.isActiveMember(1L, "admin@tenant1.test")).thenReturn(true);
        when(permissionValidator.isOwnerOrEditor(1L, "admin@tenant1.test")).thenReturn(true);
        objectMapper = new ObjectMapper();
        IntelligentEscalationController controller = new IntelligentEscalationController(escalationService, permissionValidator);
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .setControllerAdvice(new com.chatbot.core.kernel.exceptions.GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        validator.close();
    }

    @Test
    void testPostCreateEscalationRule() throws Exception {
        // Arrange
        CreateEscalationRuleRequest request = CreateEscalationRuleRequest.builder().name("Test Escalation Rule").triggerType(EscalationRule.TriggerType.WAIT_TIME_EXCEEDED).escalationAction(EscalationRule.EscalationAction.ASSIGN_TO_SUPERVISOR).priority(1).isActive(true).build();

        EscalationRuleResponse response = EscalationRuleResponse.builder().id(1L).name("Test Escalation Rule").build();

        when(escalationService.createEscalationRule(any(CreateEscalationRuleRequest.class))).thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/routing/escalation-rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1L))
                .andExpect(jsonPath("$.data.name").value("Test Escalation Rule"));
    }

    @Test
    void testCreateEscalationRuleRejectsMissingRequiredFieldsBeforeService() throws Exception {
        mockMvc.perform(post("/api/routing/escalation-rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(escalationService);
    }

    @Test
    void testGetAllEscalationRules() throws Exception {
        // Arrange
        List<EscalationRuleResponse> rules = new ArrayList<>();
        EscalationRuleResponse rule1 = EscalationRuleResponse.builder().id(1L).name("Rule 1").build();
        rules.add(rule1);

        when(escalationService.getAllEscalationRules()).thenReturn(rules);

        // Act & Assert
        mockMvc.perform(get("/api/routing/escalation-rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(1L))
                .andExpect(jsonPath("$.data[0].name").value("Rule 1"));
    }

    @Test
    void testGetEscalationRuleById() throws Exception {
        // Arrange
        EscalationRuleResponse rule = EscalationRuleResponse.builder().id(1L).name("Test Rule").build();

        when(escalationService.getEscalationRuleById(1L)).thenReturn(rule);

        // Act & Assert
        mockMvc.perform(get("/api/routing/escalation-rules/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1L))
                .andExpect(jsonPath("$.data.name").value("Test Rule"));
    }

    @Test
    void testUpdateEscalationRule() throws Exception {
        // Arrange
        UpdateEscalationRuleRequest request = UpdateEscalationRuleRequest.builder().name("Updated Rule").build();

        EscalationRuleResponse response = EscalationRuleResponse.builder().id(1L).name("Updated Rule").build();

        when(escalationService.updateEscalationRule(eq(1L), any(UpdateEscalationRuleRequest.class))).thenReturn(response);

        // Act & Assert
        mockMvc.perform(put("/api/routing/escalation-rules/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Updated Rule"));
    }

    @Test
    void testDeleteEscalationRule() throws Exception {
        // Arrange
        doNothing().when(escalationService).deleteEscalationRule(1L);

        // Act & Assert
        mockMvc.perform(delete("/api/routing/escalation-rules/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void testEvaluateEscalation() throws Exception {
        // Arrange
        EscalationContext context = EscalationContext.builder().build();
        context = EscalationContext.builder().conversationId(context.conversationId()).waitTimeMinutes(context.waitTimeMinutes()).lastResponseTime(context.lastResponseTime()).customerSatisfactionScore(context.customerSatisfactionScore()).customerPriority(context.customerPriority()).customerTier(context.customerTier()).customData(context.customData()).conversationId(1L).build();

        EscalationResult result = EscalationResult.builder()
                .conversationId(1L)
                .escalated(true)
                .escalatedToSupervisor(true)
                .escalationAction("ASSIGN_TO_SUPERVISOR")
                .build();

        when(escalationService.evaluateEscalation(eq(1L), any(EscalationContext.class))).thenReturn(result);

        // Act & Assert
        mockMvc.perform(post("/api/routing/escalation-rules/evaluate/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(context)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escalated").value(true))
                .andExpect(jsonPath("$.data.escalatedToSupervisor").value(true));
    }

    @Test
    void testGetEscalationHistory() throws Exception {
        // Arrange
        List<EscalationResult> history = new ArrayList<>();
        EscalationResult result = EscalationResult.builder()
                .conversationId(1L)
                .escalated(true)
                .build();
        history.add(result);

        when(escalationService.getEscalationHistory(1L)).thenReturn(history);

        // Act & Assert
        mockMvc.perform(get("/api/routing/escalation-rules/history/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].conversationId").value(1L));
    }
}
