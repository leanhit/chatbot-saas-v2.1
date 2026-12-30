package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.CreateFollowUpRequest;
import com.chatbot.core.customer.dto.FollowUpResponse;
import com.chatbot.core.customer.dto.UpdateFollowUpRequest;
import com.chatbot.core.customer.mapper.FollowUpMapper;
import com.chatbot.core.customer.model.CustomerProfile;
import com.chatbot.core.customer.model.FollowUp;
import com.chatbot.core.customer.model.FollowUpStatus;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.customer.repository.FollowUpRepository;
import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import com.chatbot.shared.utils.DateUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * CRUD + complete/cancel follow-up tasks, tenant-scoped.
 * Mọi timestamp dùng UTC (DateUtils.nowUtcLocalDateTime).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FollowUpService {

    private final FollowUpRepository followUpRepository;
    private final CustomerProfileRepository profileRepository;
    private final AgentRepository agentRepository;
    private final FollowUpMapper followUpMapper;
    private final TenantAuditLogService auditLogService;
    private final TenantPermissionValidator permissionValidator;

    private String currentUserEmail() {
        try {
            return permissionValidator.getCurrentUserEmail();
        } catch (Exception e) {
            return "system";
        }
    }

    // ---------- Read ----------

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<FollowUpResponse> list(Long tenantId, Long customerProfileId, FollowUpStatus status) {
        List<FollowUp> items;
        if (customerProfileId != null) {
            items = followUpRepository.findByTenantIdAndCustomerProfileIdOrderByDueAtAsc(tenantId, customerProfileId);
        } else if (status != null) {
            items = followUpRepository.findByTenantIdAndStatusOrderByDueAtAsc(tenantId, status);
        } else {
            items = followUpRepository.findByTenantIdOrderByDueAtAsc(tenantId);
        }
        return toResponses(items, tenantId);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public FollowUpResponse getById(Long id, Long tenantId) {
        FollowUp f = findForTenant(id, tenantId);
        return toResponses(List.of(f), tenantId).get(0);
    }

    // ---------- Write ----------

    @Transactional("appTransactionManager")
    public FollowUpResponse create(CreateFollowUpRequest request, Long tenantId) {
        CustomerProfile profile = profileRepository.findByIdAndTenantId(request.customerProfileId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
        validateAgent(request.assignedAgentId(), tenantId);

        FollowUp f = FollowUp.builder()
                .customerProfileId(profile.getId())
                .title(request.title().trim())
                .note(request.note())
                .dueAt(request.dueAt())
                .status(FollowUpStatus.OPEN)
                .assignedAgentId(request.assignedAgentId())
                .build();
        f.setTenantId(tenantId);
        FollowUp saved = followUpRepository.save(f);
        auditLogService.logActionAsync(tenantId, currentUserEmail(), "FOLLOW_UP_CREATED",
                "followUpId=" + saved.getId() + ", customerProfileId=" + profile.getId());
        log.info("📌 Follow-up {} created for customer {} (tenant {})", saved.getId(), profile.getId(), tenantId);
        return toResponses(List.of(saved), tenantId).get(0);
    }

    @Transactional("appTransactionManager")
    public FollowUpResponse update(Long id, UpdateFollowUpRequest request, Long tenantId) {
        FollowUp f = findForTenant(id, tenantId);
        if (request.title() != null && !request.title().isBlank()) {
            f.setTitle(request.title().trim());
        }
        if (request.note() != null) {
            f.setNote(request.note());
        }
        if (request.dueAt() != null) {
            f.setDueAt(request.dueAt());
        }
        if (request.assignedAgentId() != null) {
            validateAgent(request.assignedAgentId(), tenantId);
            f.setAssignedAgentId(request.assignedAgentId());
        }
        if (request.status() != null) {
            applyStatus(f, request.status());
        }
        FollowUp saved = followUpRepository.save(f);
        auditLogService.logActionAsync(tenantId, currentUserEmail(), "FOLLOW_UP_UPDATED",
                "followUpId=" + id + ", status=" + saved.getStatus());
        return toResponses(List.of(saved), tenantId).get(0);
    }

    @Transactional("appTransactionManager")
    public FollowUpResponse complete(Long id, Long tenantId) {
        return transition(id, FollowUpStatus.COMPLETED, tenantId);
    }

    @Transactional("appTransactionManager")
    public FollowUpResponse cancel(Long id, Long tenantId) {
        return transition(id, FollowUpStatus.CANCELLED, tenantId);
    }

    @Transactional("appTransactionManager")
    public void delete(Long id, Long tenantId) {
        FollowUp f = findForTenant(id, tenantId);
        f.softDelete();
        followUpRepository.save(f);
        auditLogService.logActionAsync(tenantId, currentUserEmail(), "FOLLOW_UP_DELETED",
                "followUpId=" + id);
    }

    // ---------- Reminder (scheduler) ----------

    /**
     * Claim reminder cho một follow-up. Trả true nếu claim thành công
     * (tức là chưa có instance nào gửi reminder trước đó).
     */
    @Transactional("appTransactionManager")
    public boolean claimReminder(Long followUpId) {
        return followUpRepository.claimReminder(followUpId, DateUtils.nowUtcLocalDateTime()) == 1;
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<FollowUp> findDueForReminder(LocalDateTime now) {
        return followUpRepository.findDueForReminder(now);
    }

    // ---------- Helpers ----------

    private FollowUpResponse transition(Long id, FollowUpStatus target, Long tenantId) {
        FollowUp f = findForTenant(id, tenantId);
        if (f.getStatus() != FollowUpStatus.OPEN) {
            throw new IllegalStateException("Follow-up is not OPEN (current: " + f.getStatus() + ")");
        }
        applyStatus(f, target);
        FollowUp saved = followUpRepository.save(f);
        auditLogService.logActionAsync(tenantId, currentUserEmail(), "FOLLOW_UP_" + target.name(),
                "followUpId=" + id);
        return toResponses(List.of(saved), tenantId).get(0);
    }

    private void applyStatus(FollowUp f, FollowUpStatus status) {
        f.setStatus(status);
        if (status == FollowUpStatus.COMPLETED) {
            f.setCompletedAt(DateUtils.nowUtcLocalDateTime());
            f.setCompletedBy(currentUserEmail());
        } else if (status == FollowUpStatus.OPEN) {
            f.setCompletedAt(null);
            f.setCompletedBy(null);
        }
    }

    private FollowUp findForTenant(Long id, Long tenantId) {
        return followUpRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Follow-up not found"));
    }

    private void validateAgent(Long agentId, Long tenantId) {
        if (agentId == null) return;
        agentRepository.findByIdAndTenantId(agentId, tenantId)
                .filter(Agent::getActive)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found in tenant"));
    }

    private List<FollowUpResponse> toResponses(List<FollowUp> items, Long tenantId) {
        if (items.isEmpty()) return List.of();

        List<Long> profileIds = items.stream().map(FollowUp::getCustomerProfileId).distinct().toList();
        Map<Long, String> profileNames = profileRepository.findAllById(profileIds).stream()
                .filter(p -> tenantId.equals(p.getTenantId()))
                .collect(Collectors.toMap(CustomerProfile::getId, CustomerProfile::getName, (a, b) -> a));

        List<Long> agentIds = items.stream().map(FollowUp::getAssignedAgentId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, String> agentNames = agentIds.isEmpty() ? Map.of()
                : agentRepository.findAllById(agentIds).stream()
                        .filter(a -> tenantId.equals(a.getTenantId()))
                        .collect(Collectors.toMap(Agent::getId, Agent::getName, (a, b) -> a));

        return items.stream()
                .map(f -> followUpMapper.toResponse(f,
                        profileNames.get(f.getCustomerProfileId()),
                        f.getAssignedAgentId() != null ? agentNames.get(f.getAssignedAgentId()) : null))
                .toList();
    }
}
