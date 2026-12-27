package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.model.*;
import com.chatbot.core.routing.service.IntelligentSupervisorService;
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

class SupervisorControllerIntegrationTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private LocalValidatorFactoryBean validator;

    @Mock
    private IntelligentSupervisorService supervisorService;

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
        IntelligentSupervisorController controller = new IntelligentSupervisorController(supervisorService, permissionValidator);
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
    void testPostStartSession() throws Exception {
        // Arrange
        CreateSupervisorSessionRequest request = new CreateSupervisorSessionRequest(
                100L, 200L, SupervisorSession.SessionType.MONITORING, null, null, null, null);

        SupervisorSessionResponse response = SupervisorSessionResponse.builder().id(1L).supervisorId(100L).conversationId(200L).build();

        when(supervisorService.startSupervisorSession(any(CreateSupervisorSessionRequest.class))).thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/routing/supervisor-sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1L))
                .andExpect(jsonPath("$.data.supervisorId").value(100L));
    }

    @Test
    void testPostStartSessionRejectsMissingRequiredFieldsBeforeService() throws Exception {
        mockMvc.perform(post("/api/routing/supervisor-sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(supervisorService);
    }

    @Test
    void testPostIntervene() throws Exception {
        // Arrange
        SupervisorSessionResponse response = SupervisorSessionResponse.builder().id(1L).interventionCount(1).build();

        when(supervisorService.recordIntervention(1L)).thenReturn(response);

        // Act & Assert
        mockMvc.perform(put("/api/routing/supervisor-sessions/1/intervention"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interventionCount").value(1));
    }

    @Test
    void testPostEndSession() throws Exception {
        // Arrange
        Map<String, Object> request = new HashMap<>();
        request.put("notes", "Test notes");
        request.put("rating", 5);

        SupervisorSessionResponse response = SupervisorSessionResponse.builder().id(1L).sessionStatus(SupervisorSession.SessionStatus.ENDED).build();

        when(supervisorService.endSupervisorSession(eq(1L), eq("Test notes"), eq(5))).thenReturn(response);

        // Act & Assert
        mockMvc.perform(put("/api/routing/supervisor-sessions/1/end")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sessionStatus").value("ENDED"));
    }

    @Test
    void testGetSessionsBySupervisor() throws Exception {
        // Arrange
        List<SupervisorSessionResponse> sessions = new ArrayList<>();
        SupervisorSessionResponse session1 = SupervisorSessionResponse.builder().id(1L).supervisorId(100L).build();
        sessions.add(session1);

        when(supervisorService.getSupervisorSessionsBySupervisor(100L)).thenReturn(sessions);

        // Act & Assert
        mockMvc.perform(get("/api/routing/supervisor-sessions/supervisor/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].supervisorId").value(100L));
    }

    @Test
    void testGetSessionsByConversation() throws Exception {
        // Arrange
        List<SupervisorSessionResponse> sessions = new ArrayList<>();
        SupervisorSessionResponse session1 = SupervisorSessionResponse.builder().id(1L).conversationId(200L).build();
        sessions.add(session1);

        when(supervisorService.getSupervisorSessionsByConversation(200L)).thenReturn(sessions);

        // Act & Assert
        mockMvc.perform(get("/api/routing/supervisor-sessions/conversation/200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].conversationId").value(200L));
    }

    @Test
    void testGetActiveCount() throws Exception {
        // Arrange
        when(supervisorService.getActiveSessionCount(100L)).thenReturn(5L);

        // Act & Assert
        mockMvc.perform(get("/api/routing/supervisor-sessions/active/count/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(5));
    }

    @Test
    void testPostTakeover() throws Exception {
        // Arrange
        Map<String, Object> request = new HashMap<>();
        request.put("supervisorId", 100L);
        request.put("conversationId", 200L);
        request.put("sessionType", "TAKEOVER");

        SupervisorTakeoverResult result = new SupervisorTakeoverResult(
                null, null, true, 1L, null, null, null, null);

        when(supervisorService.takeoverConversation(eq(100L), eq(200L), eq(SupervisorSession.SessionType.TAKEOVER)))
                .thenReturn(result);

        // Act & Assert
        mockMvc.perform(post("/api/routing/supervisor-sessions/takeover")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true));
    }

    @Test
    void testPostTakeoverDefaultsSessionTypeWhenOmitted() throws Exception {
        SupervisorTakeoverResult result = new SupervisorTakeoverResult(
                null, null, true, 1L, null, null, null, null);

        when(supervisorService.takeoverConversation(eq(100L), eq(200L), eq(SupervisorSession.SessionType.TAKEOVER)))
                .thenReturn(result);

        mockMvc.perform(post("/api/routing/supervisor-sessions/takeover")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supervisorId\":100,\"conversationId\":200}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true));
    }

    @Test
    void testSendWhisperUsesContentField() throws Exception {
        mockMvc.perform(post("/api/routing/supervisor-sessions/1/whisper")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Please review\"}"))
                .andExpect(status().isOk());

        verify(supervisorService).sendWhisper(1L, "Please review");
    }

    @Test
    void testInvalidSessionStartRejected() throws Exception {
        // Arrange
        CreateSupervisorSessionRequest request = new CreateSupervisorSessionRequest(
                100L, 200L, SupervisorSession.SessionType.MONITORING, null, null, null, null);

        when(supervisorService.startSupervisorSession(any(CreateSupervisorSessionRequest.class)))
                .thenThrow(new IllegalStateException("Active session already exists"));

        // Act & Assert
        mockMvc.perform(post("/api/routing/supervisor-sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }
}
