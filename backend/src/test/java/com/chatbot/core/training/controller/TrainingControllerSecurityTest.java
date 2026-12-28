package com.chatbot.core.training.controller;

import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.training.dto.AgentTrainingProgressRequest;
import com.chatbot.core.training.mapper.TrainingMapper;
import com.chatbot.core.training.model.AgentCertification;
import com.chatbot.core.training.model.AgentTrainingProgress;
import com.chatbot.core.training.repository.AgentSkillRepository;
import com.chatbot.core.training.repository.AgentTrainingProgressRepository;
import com.chatbot.core.training.service.CertificationService;
import com.chatbot.core.training.service.OnboardingService;
import com.chatbot.core.training.service.SkillAssessmentService;
import com.chatbot.core.training.service.TrainingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @Test
    void awardCertificationIgnoresClientIssuedByAndUsesAuthenticatedEmail() {
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        AgentRepository agentRepository = mock(AgentRepository.class);
        CertificationService certificationService = mock(CertificationService.class);
        TenantContext.setTenantId(7L);
        when(permissionValidator.getCurrentUserEmail()).thenReturn("owner@tenant.test");
        when(permissionValidator.isOwnerOrEditor(7L, "owner@tenant.test")).thenReturn(true);
        when(agentRepository.findByIdAndTenantId(5L, 7L)).thenReturn(Optional.of(new Agent()));
        when(certificationService.awardCertification(5L, 2L, "owner@tenant.test", 7L))
                .thenReturn(new AgentCertification());

        TrainingController controller = new TrainingController(
                mock(TrainingService.class),
                mock(SkillAssessmentService.class),
                certificationService,
                mock(OnboardingService.class),
                permissionValidator,
                mock(AgentTrainingProgressRepository.class),
                agentRepository,
                mock(AgentSkillRepository.class),
                mock(TrainingMapper.class));

        TrainingController.AwardCertificationRequest req = new TrainingController.AwardCertificationRequest();
        req.agentId = 5L;
        req.certificationLevelId = 2L;
        req.issuedBy = "spoofed@evil.test";
        controller.awardCertification(req);

        verify(certificationService).awardCertification(5L, 2L, "owner@tenant.test", 7L);

        CertificationController certController = new CertificationController(
                certificationService, permissionValidator, mock(TrainingMapper.class));
        certController.awardCertification(5L, 2L, "spoofed@evil.test");

        verify(certificationService, times(2)).awardCertification(5L, 2L, "owner@tenant.test", 7L);
    }

    @Test
    void urlValidatorAllowsHttpHttpsAndRootRelativeAndRejectsUnsafeSchemes() {
        assertEquals("https://example.com/doc", TrainingUrlValidator.validateOptionalUrl("https://example.com/doc", "externalUrl"));
        assertEquals("http://example.com/doc", TrainingUrlValidator.validateOptionalUrl("http://example.com/doc", "externalUrl"));
        assertEquals("/api/files/manual.pdf", TrainingUrlValidator.validateOptionalUrl("/api/files/manual.pdf", "fileUrl"));

        assertThrows(IllegalArgumentException.class, () -> TrainingUrlValidator.validateOptionalUrl("javascript:alert(1)", "externalUrl"));
        assertThrows(IllegalArgumentException.class, () -> TrainingUrlValidator.validateOptionalUrl("data:text/html,<script>", "fileUrl"));
        assertThrows(IllegalArgumentException.class, () -> TrainingUrlValidator.validateOptionalUrl("//evil.com/phish", "externalUrl"));
    }

    @Test
    void updateProgressRejectsOutOfRangeQuizScore() {
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        AgentTrainingProgressRepository progressRepo = mock(AgentTrainingProgressRepository.class);
        AgentRepository agentRepository = mock(AgentRepository.class);
        SkillAssessmentService skillService = mock(SkillAssessmentService.class);
        TenantContext.setTenantId(7L);

        AgentTrainingProgress existing = new AgentTrainingProgress();
        existing.setId(11L);
        existing.setTenantId(7L);
        existing.setAgentId(5L);
        when(progressRepo.findById(11L)).thenReturn(Optional.of(existing));
        when(agentRepository.findByIdAndTenantId(5L, 7L)).thenReturn(Optional.of(new Agent()));
        when(permissionValidator.getCurrentUserEmail()).thenReturn("owner@tenant.test");
        when(permissionValidator.isOwnerOrEditor(7L, "owner@tenant.test")).thenReturn(true);

        TrainingController controller = new TrainingController(
                mock(TrainingService.class),
                skillService,
                mock(CertificationService.class),
                mock(OnboardingService.class),
                permissionValidator,
                progressRepo,
                agentRepository,
                mock(AgentSkillRepository.class),
                mock(TrainingMapper.class));

        AgentTrainingProgressRequest badReq = new AgentTrainingProgressRequest(
                null, null, 150, null, null, null, null);
        assertThrows(IllegalArgumentException.class, () -> controller.updateProgress(11L, badReq));
        verifyNoInteractions(skillService);
    }
}
