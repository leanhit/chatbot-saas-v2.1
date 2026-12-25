package com.chatbot.core.training.controller;

import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.training.mapper.TrainingMapper;
import com.chatbot.core.training.repository.AgentSkillRepository;
import com.chatbot.core.training.repository.AgentTrainingProgressRepository;
import com.chatbot.core.training.service.CertificationService;
import com.chatbot.core.training.service.OnboardingService;
import com.chatbot.core.training.service.SkillAssessmentService;
import com.chatbot.core.training.service.TrainingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class TrainingControllerSecurityTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void getAllMaterialsRejectsNonActiveMember() {
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        TrainingService trainingService = mock(TrainingService.class);
        TenantContext.setTenantId(7L);
        when(permissionValidator.getCurrentUserEmail()).thenReturn("outsider@x.com");
        when(permissionValidator.isActiveMember(7L, "outsider@x.com")).thenReturn(false);

        TrainingController controller = new TrainingController(
                trainingService,
                mock(SkillAssessmentService.class),
                mock(CertificationService.class),
                mock(OnboardingService.class),
                permissionValidator,
                mock(AgentTrainingProgressRepository.class),
                mock(AgentRepository.class),
                mock(AgentSkillRepository.class),
                mock(TrainingMapper.class));

        assertThrows(InsufficientPermissionException.class, () -> controller.getAllMaterials(null, null));
        verifyNoInteractions(trainingService);
    }

    @Test
    void startOnboardingTaskRejectsUnauthorizedCallerBeforeService() {
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        AgentRepository agentRepository = mock(AgentRepository.class);
        OnboardingService onboardingService = mock(OnboardingService.class);
        TenantContext.setTenantId(7L);
        when(agentRepository.findByIdAndTenantId(5L, 7L)).thenReturn(Optional.empty());

        TrainingController controller = new TrainingController(
                mock(TrainingService.class),
                mock(SkillAssessmentService.class),
                mock(CertificationService.class),
                onboardingService,
                permissionValidator,
                mock(AgentTrainingProgressRepository.class),
                agentRepository,
                mock(AgentSkillRepository.class),
                mock(TrainingMapper.class));

        TrainingController.StartTaskRequest request = new TrainingController.StartTaskRequest();
        request.agentId = 5L;

        assertThrows(IllegalArgumentException.class, () -> controller.startOnboardingTask(10L, request));
        verifyNoInteractions(onboardingService);
    }
}
