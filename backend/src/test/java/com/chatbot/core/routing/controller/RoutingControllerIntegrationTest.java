package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.model.*;
import com.chatbot.core.routing.service.IntelligentRoutingService;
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

class RoutingControllerIntegrationTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private LocalValidatorFactoryBean validator;

    @Mock
    private IntelligentRoutingService routingService;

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
        IntelligentRoutingController controller = new IntelligentRoutingController(routingService, permissionValidator);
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
    void testPostCreateRoutingRule() throws Exception {
        // Arrange
        CreateRoutingRuleRequest request = CreateRoutingRuleRequest.builder().name("Test Rule").ruleType(RoutingRule.RoutingRuleType.PRIORITY_BASED).priority(1).targetType(RoutingRule.TargetType.AGENT).isActive(true).build();

        RoutingRuleConfigResponse response = RoutingRuleConfigResponse.builder().id(1L).name("Test Rule").build();

        when(routingService.createRoutingRule(any(CreateRoutingRuleRequest.class))).thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/routing/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1L))
                .andExpect(jsonPath("$.data.name").value("Test Rule"));
    }

    @Test
    void testCreateRoutingRuleRejectsMissingRequiredFieldsBeforeService() throws Exception {
        mockMvc.perform(post("/api/routing/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(routingService);
    }

    @Test
    void testGetAllRoutingRules() throws Exception {
        // Arrange
        List<RoutingRuleConfigResponse> rules = new ArrayList<>();
        RoutingRuleConfigResponse rule1 = RoutingRuleConfigResponse.builder().id(1L).name("Rule 1").build();
        rules.add(rule1);

        when(routingService.getAllRoutingRules()).thenReturn(rules);

        // Act & Assert
        mockMvc.perform(get("/api/routing/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(1L))
                .andExpect(jsonPath("$.data[0].name").value("Rule 1"));
    }

    @Test
    void testGetRoutingRuleById() throws Exception {
        // Arrange
        RoutingRuleConfigResponse rule = RoutingRuleConfigResponse.builder().id(1L).name("Test Rule").build();

        when(routingService.getRoutingRuleById(1L)).thenReturn(rule);

        // Act & Assert
        mockMvc.perform(get("/api/routing/rules/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1L))
                .andExpect(jsonPath("$.data.name").value("Test Rule"));
    }

    @Test
    void testUpdateRoutingRule() throws Exception {
        // Arrange
        UpdateRoutingRuleRequest request = UpdateRoutingRuleRequest.builder().name("Updated Rule").build();

        RoutingRuleConfigResponse response = RoutingRuleConfigResponse.builder().id(1L).name("Updated Rule").build();

        when(routingService.updateRoutingRule(eq(1L), any(UpdateRoutingRuleRequest.class))).thenReturn(response);

        // Act & Assert
        mockMvc.perform(put("/api/routing/rules/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Updated Rule"));
    }

    @Test
    void testDeleteRoutingRule() throws Exception {
        // Arrange
        doNothing().when(routingService).deleteRoutingRule(1L);

        // Act & Assert
        mockMvc.perform(delete("/api/routing/rules/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void testRouteConversation() throws Exception {
        // Arrange
        Map<String, Object> context = new HashMap<>();
        context.put("test", "value");

        RoutingAssignmentResult result = RoutingAssignmentResult.builder()
                .conversationId(1L)
                .assigned(true)
                .assignedAgentId(10L)
                .routingStrategy("PRIORITY_BASED")
                .build();

        when(routingService.routeConversation(eq(1L), any(Map.class))).thenReturn(result);

        // Act & Assert
        mockMvc.perform(post("/api/routing/rules/route/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(context)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assigned").value(true))
                .andExpect(jsonPath("$.data.assignedAgentId").value(10L));
    }

    @Test
    void testGetRoutingHistory() throws Exception {
        // Arrange
        List<RoutingAssignmentResult> history = new ArrayList<>();
        RoutingAssignmentResult result = RoutingAssignmentResult.builder()
                .conversationId(1L)
                .assigned(true)
                .assignedAgentId(10L)
                .build();
        history.add(result);

        when(routingService.getRoutingHistory(1L)).thenReturn(history);

        // Act & Assert
        mockMvc.perform(get("/api/routing/rules/history/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].conversationId").value(1L));
    }
}
