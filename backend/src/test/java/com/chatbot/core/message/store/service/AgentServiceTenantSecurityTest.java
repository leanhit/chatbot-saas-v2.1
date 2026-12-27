package com.chatbot.core.message.store.service;

import com.chatbot.core.message.store.dto.AgentRequest;
import com.chatbot.core.message.store.dto.AgentResponse;
import com.chatbot.core.message.store.mapper.AgentMapper;
import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.training.service.OnboardingService;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgentServiceTenantSecurityTest {

    @Mock private AgentRepository agentRepository;
    @Mock private AgentMapper agentMapper;
    @Mock private OnboardingService onboardingService;
    @Mock private TenantAuditLogService auditLogService;
    @Mock private TenantPermissionValidator permissionValidator;

    private AgentService service;

    @BeforeEach
    void setUp() {
        service = new AgentService(
                agentRepository, agentMapper, onboardingService, auditLogService, permissionValidator);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void updateAgentFromDtoSetsTenantAndPreservesCurrentLoad() {
        Agent existing = new Agent();
        existing.setId(5L);
        existing.setTenantId(7L);
        existing.setCurrentLoad(2);
        existing.setMaxConcurrentConversations(5);
        when(agentRepository.findByIdAndTenantId(5L, 7L)).thenReturn(Optional.of(existing));
        when(agentRepository.save(existing)).thenReturn(existing);
        when(agentMapper.toResponse(existing)).thenReturn(mock(AgentResponse.class));
        when(permissionValidator.getCurrentUserEmail()).thenReturn("owner@t.com");

        AgentRequest request = new AgentRequest(
                "Agent Name", "agent@t.com", "AGENT", "ONLINE",
                null, 5, Set.of("sales"), null, true, null, null, null);

        service.updateAgentFromDto(5L, request, 7L);

        assertEquals(2, existing.getCurrentLoad());
        assertEquals("Agent Name", existing.getName());
        verify(agentRepository).save(existing);
    }

    @Test
    void deleteAgentRejectsCrossTenantId() {
        when(agentRepository.findByIdAndTenantId(5L, 7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.deleteAgent(5L, 7L));
        verify(agentRepository, never()).delete(any());
    }

    @Test
    void incrementAgentLoadUsesTenantContextLookup() {
        TenantContext.setTenantId(7L);
        when(agentRepository.findByIdAndTenantId(5L, 7L)).thenReturn(Optional.empty());

        service.incrementAgentLoad(5L);

        verify(agentRepository).findByIdAndTenantId(5L, 7L);
        verify(agentRepository, never()).findById(any());
        verify(agentRepository, never()).save(any());
    }
}
