package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.CreateEscalationRuleRequest;
import com.chatbot.core.routing.dto.CreateRoutingRuleRequest;
import com.chatbot.core.routing.dto.CreateSupervisorSessionRequest;
import com.chatbot.core.routing.dto.CreateTransferRequest;
import com.chatbot.core.routing.dto.SendSupervisorWhisperRequest;
import com.chatbot.core.routing.service.IntelligentEscalationService;
import com.chatbot.core.routing.service.IntelligentRoutingService;
import com.chatbot.core.routing.service.IntelligentSupervisorService;
import com.chatbot.core.routing.service.TransferService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class RoutingControllerSecurityTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void transferAndWorkloadControllersRejectNonActiveMembers() {
        TenantContext.setTenantId(1L);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        when(permissionValidator.getCurrentUserEmail()).thenReturn("outsider@test");
        when(permissionValidator.isActiveMember(1L, "outsider@test")).thenReturn(false);

        TransferService transferService = mock(TransferService.class);
        TransferController transferController = new TransferController(transferService, permissionValidator);
        assertThrows(InsufficientPermissionException.class, () -> transferController.getAllTransfers());
        assertThrows(InsufficientPermissionException.class, () -> transferController.getPendingTransfers());
        assertThrows(InsufficientPermissionException.class, () -> transferController.getTransfer(1L));
        assertThrows(InsufficientPermissionException.class, () -> transferController.createTransfer(mock(CreateTransferRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> transferController.acceptTransfer(1L));
        assertThrows(InsufficientPermissionException.class, () -> transferController.rejectTransfer(1L, null));
        assertThrows(InsufficientPermissionException.class, () -> transferController.completeTransfer(1L));
        verifyNoInteractions(transferService);

        IntelligentRoutingService routingService = mock(IntelligentRoutingService.class);
        AgentWorkloadController workloadController = new AgentWorkloadController(routingService, permissionValidator);
        assertThrows(InsufficientPermissionException.class, () -> workloadController.getAgentWorkloads(null, null));
        assertThrows(InsufficientPermissionException.class, () -> workloadController.getAgentWorkload(1L));
        verifyNoInteractions(routingService);
    }

    @Test
    void intelligentControllersEnforceTenantMembershipAndOwnerOrEditorOnMutations() {
        TenantContext.setTenantId(1L);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        IntelligentRoutingService routingService = mock(IntelligentRoutingService.class);
        IntelligentEscalationService escalationService = mock(IntelligentEscalationService.class);
        IntelligentSupervisorService supervisorService = mock(IntelligentSupervisorService.class);

        IntelligentRoutingController routingController = new IntelligentRoutingController(routingService, permissionValidator);
        IntelligentEscalationController escalationController = new IntelligentEscalationController(escalationService, permissionValidator);
        IntelligentSupervisorController supervisorController = new IntelligentSupervisorController(supervisorService, permissionValidator);

        when(permissionValidator.getCurrentUserEmail()).thenReturn("foreign-admin@platform.test");
        when(permissionValidator.isActiveMember(1L, "foreign-admin@platform.test")).thenReturn(false);
        assertThrows(InsufficientPermissionException.class, () -> routingController.getAllRoutingRules());
        assertThrows(InsufficientPermissionException.class, () -> routingController.routeConversation(1L, Map.of()));
        assertThrows(InsufficientPermissionException.class, () -> escalationController.getAllEscalationRules());
        assertThrows(InsufficientPermissionException.class, () -> supervisorController.getAllSessions(Map.of()));
        assertThrows(InsufficientPermissionException.class, () -> supervisorController.isConversationTakenOver(1L));

        when(permissionValidator.getCurrentUserEmail()).thenReturn("member@tenant1.test");
        when(permissionValidator.isActiveMember(1L, "member@tenant1.test")).thenReturn(true);
        when(permissionValidator.isOwnerOrEditor(1L, "member@tenant1.test")).thenReturn(false);
        assertThrows(InsufficientPermissionException.class, () -> routingController.createRoutingRule(mock(CreateRoutingRuleRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> routingController.deleteRoutingRule(1L));
        assertThrows(InsufficientPermissionException.class, () -> escalationController.createEscalationRule(mock(CreateEscalationRuleRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> escalationController.deleteEscalationRule(1L));
        assertThrows(InsufficientPermissionException.class, () -> supervisorController.startSession(mock(CreateSupervisorSessionRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> supervisorController.sendWhisper(1L, new SendSupervisorWhisperRequest("hi")));
        assertThrows(InsufficientPermissionException.class, () -> supervisorController.deleteSession(1L));

        verifyNoInteractions(routingService, escalationService, supervisorService);
    }
}
