package com.chatbot.core.training.controller;

import com.chatbot.core.training.model.AgentCertification;
import com.chatbot.core.training.model.CertificationLevel;
import com.chatbot.core.training.service.CertificationService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.chatbot.core.training.dto.CertificationLevelResponse;
import com.chatbot.core.training.dto.AgentCertificationResponse;
import com.chatbot.core.training.dto.CertificationLevelRequest;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/certifications")
@RequiredArgsConstructor
public class CertificationController {

    private final CertificationService certificationService;
    private final TenantPermissionValidator permissionValidator;
    private final com.chatbot.core.training.mapper.TrainingMapper trainingMapper;

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can modify certifications");
        }
    }

    private Long requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "You are not an active member of this tenant");
        }
        return tenantId;
    }

    @GetMapping("/levels")
    public ResponseEntity<ApiResponse<List<CertificationLevelResponse>>> getAllCertificationLevels() {
        Long tenantId = requireActiveMember();
        List<CertificationLevel> levels = certificationService.getAllCertificationLevels(tenantId);
        return ResponseEntity.ok(ApiResponse.success(levels.stream().map(trainingMapper::toResponse).toList()));
    }

    @PostMapping("/levels")
    public ResponseEntity<ApiResponse<CertificationLevelResponse>> createCertificationLevel(@Valid @RequestBody CertificationLevelRequest request) {
        requireOwnerOrEditor();
        CertificationLevel level = new CertificationLevel();
        level.setLevelName(request.levelName());
        level.setDescription(request.description());
        level.setRequiredTrainingIds(request.requiredTrainingIds());
        level.setRequiredSkillScores(request.requiredSkillScores());
        level.setRequiredStats(request.requiredStats());
        level.setBadgeIcon(request.badgeIcon());
        level.setBadgeColor(request.badgeColor());
        level.setDisplayOrder(request.displayOrder());
        if (request.active() != null) {
            level.setActive(request.active());
        }
        level.setValidityDays(request.validityDays());
        CertificationLevel created = certificationService.createCertificationLevel(level);
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(created)));
    }

    @PostMapping("/award")
    public ResponseEntity<ApiResponse<AgentCertificationResponse>> awardCertification(
            @RequestParam Long agentId,
            @RequestParam Long certificationLevelId,
            @RequestParam(required = false) String issuedBy) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        // Always derive issuer from the authenticated user instead of trusting client input.
        String authenticatedIssuer = permissionValidator.getCurrentUserEmail();
        AgentCertification certification = certificationService.awardCertification(
                agentId, certificationLevelId, authenticatedIssuer, tenantId);
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(certification)));
    }

    @GetMapping("/agent/{agentId}")
    public ResponseEntity<ApiResponse<List<AgentCertificationResponse>>> getAgentCertifications(@PathVariable Long agentId) {
        Long tenantId = requireActiveMember();
        List<AgentCertification> certifications = certificationService.getAgentCertifications(agentId, tenantId);
        return ResponseEntity.ok(ApiResponse.success(certifications.stream().map(trainingMapper::toResponse).toList()));
    }
}
