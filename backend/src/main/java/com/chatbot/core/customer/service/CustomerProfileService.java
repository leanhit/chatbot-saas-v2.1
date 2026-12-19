package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.*;
import com.chatbot.core.customer.mapper.CustomerProfileMapper;
import com.chatbot.core.customer.model.CustomerNote;
import com.chatbot.core.customer.model.CustomerPipelineStage;
import com.chatbot.core.customer.model.CustomerProfile;
import com.chatbot.core.customer.model.Feedback;
import com.chatbot.core.customer.repository.CustomerNoteRepository;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.customer.repository.FeedbackRepository;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerProfileService {

    private final CustomerProfileRepository customerProfileRepository;
    private final FeedbackRepository feedbackRepository;
    private final CustomerNoteRepository customerNoteRepository;
    private final TenantAuditLogService auditLogService;
    private final TenantPermissionValidator permissionValidator;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final CustomerProfileMapper customerProfileMapper;

    private String currentUserEmail() {
        try {
            return permissionValidator.getCurrentUserEmail();
        } catch (Exception e) {
            return "system";
        }
    }

    public CustomerProfileResponse createCustomerProfile(CreateCustomerProfileRequest request, Long tenantId) {
        log.info("Creating customer profile for externalId: {}, tenantId: {}", request.externalId(), tenantId);

        if (customerProfileRepository.existsByExternalIdAndTenantId(request.externalId(), tenantId)) {
            throw new IllegalArgumentException("Customer profile with externalId " + request.externalId() + " already exists");
        }

        CustomerProfile profile = CustomerProfile.builder()
                .externalId(request.externalId())
                .name(request.name())
                .email(request.email())
                .phone(request.phone())
                .avatarUrl(request.avatarUrl())
                .status(request.status() != null ? CustomerProfile.CustomerStatus.valueOf(request.status()) : CustomerProfile.CustomerStatus.ACTIVE)
                .tier(request.tier() != null ? CustomerProfile.CustomerTier.valueOf(request.tier()) : CustomerProfile.CustomerTier.FREE)
                .firstContactAt(DateUtils.nowUtcLocalDateTime())
                .lastContactAt(DateUtils.nowUtcLocalDateTime())
                .totalConversations(0)
                .totalMessages(0)
                .customAttributes(request.customAttributes())
                .tags(request.tags())
                .preferredLanguage(request.preferredLanguage())
                .timezone(request.timezone())
                .isBlocked(false)
                .build();

        profile.setTenantId(tenantId);

        CustomerProfile saved = customerProfileRepository.save(profile);
        log.info("Customer profile created with id: {}", saved.getId());
        return toDto(saved);
    }

    public CustomerProfileResponse getCustomerProfileById(Long id, Long tenantId) {
        CustomerProfile profile = customerProfileRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Customer profile not found with id: " + id));

        if (!profile.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Access denied: Customer profile does not belong to tenant");
        }

        return toDto(profile);
    }

    public CustomerProfileResponse getCustomerProfileByExternalId(String externalId, Long tenantId) {
        CustomerProfile profile = customerProfileRepository.findByExternalIdAndTenantId(externalId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Customer profile not found with externalId: " + externalId));
        return toDto(profile);
    }

    public List<CustomerProfileResponse> getAllCustomerProfiles(Long tenantId) {
        List<CustomerProfile> profiles = customerProfileRepository.findByTenantId(tenantId);
        return profiles.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<CustomerProfileResponse> getCustomerProfilesByStatus(Long tenantId, String status) {
        List<CustomerProfile> profiles = customerProfileRepository.findByTenantIdAndStatus(
                tenantId, CustomerProfile.CustomerStatus.valueOf(status));
        return profiles.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<CustomerProfileResponse> getCustomerProfilesByTier(Long tenantId, String tier) {
        List<CustomerProfile> profiles = customerProfileRepository.findByTenantIdAndTier(
                tenantId, CustomerProfile.CustomerTier.valueOf(tier));
        return profiles.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public CustomerProfileResponse updateCustomerProfile(Long id, UpdateCustomerProfileRequest request, Long tenantId) {
        CustomerProfile profile = customerProfileRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Customer profile not found with id: " + id));

        if (!profile.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Access denied: Customer profile does not belong to tenant");
        }

        if (request.name() != null) profile.setName(request.name());
        if (request.email() != null) profile.setEmail(request.email());
        if (request.phone() != null) profile.setPhone(request.phone());
        if (request.avatarUrl() != null) profile.setAvatarUrl(request.avatarUrl());
        if (request.status() != null) profile.setStatus(CustomerProfile.CustomerStatus.valueOf(request.status()));
        if (request.tier() != null) profile.setTier(CustomerProfile.CustomerTier.valueOf(request.tier()));
        if (request.preferredLanguage() != null) profile.setPreferredLanguage(request.preferredLanguage());
        if (request.timezone() != null) profile.setTimezone(request.timezone());
        if (request.customAttributes() != null) profile.setCustomAttributes(request.customAttributes());
        if (request.tags() != null) profile.setTags(request.tags());
        if (request.isBlocked() != null) {
            profile.setIsBlocked(request.isBlocked());
            if (request.isBlocked()) {
                profile.setBlockedReason(request.blockedReason());
                profile.setBlockedAt(DateUtils.nowUtcLocalDateTime());
                profile.setStatus(CustomerProfile.CustomerStatus.BLOCKED);
            } else {
                profile.setBlockedReason(null);
                profile.setBlockedAt(null);
                profile.setStatus(CustomerProfile.CustomerStatus.ACTIVE);
            }
        }

        CustomerProfile saved = customerProfileRepository.save(profile);
        log.info("Customer profile updated with id: {}", saved.getId());
        return toDto(saved);
    }

    @Transactional(value = "appTransactionManager", rollbackFor = Exception.class)
    public CustomerProfileResponse updatePipelineStage(
            Long id, UpdateCustomerStageRequest request, Long tenantId, String actorEmail) {
        CustomerProfile profile = customerProfileRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Customer profile not found for tenant: " + id));

        if (!request.expectedVersion().equals(profile.getVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Customer profile changed since it was loaded; refresh and try again");
        }

        CustomerPipelineStage previousStage = profile.getPipelineStage();
        if (previousStage == request.stage()) {
            return toDto(profile);
        }

        profile.setPipelineStage(request.stage());
        CustomerProfile saved;
        try {
            saved = customerProfileRepository.saveAndFlush(profile);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Customer profile changed concurrently; refresh and try again", e);
        }

        String details = "customerProfileId=" + id
                + ", from=" + previousStage
                + ", to=" + request.stage()
                + (request.reason() == null || request.reason().isBlank()
                        ? ""
                        : ", reason=" + request.reason().trim());
        auditLogService.logActionAsync(tenantId, actorEmail, "CUSTOMER_PIPELINE_STAGE_CHANGED", details);
        return toDto(saved);
    }

    @Transactional
    public void deleteCustomerProfile(Long id, Long tenantId) {
        CustomerProfile profile = customerProfileRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Customer profile not found with id: " + id));

        if (!profile.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Access denied: Customer profile does not belong to tenant");
        }

        customerProfileRepository.delete(profile);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "CUSTOMER_PROFILE_DELETED", "customerProfileId=" + id);
        log.info("Customer profile deleted with id: {}", id);
    }

    /**
     * GDPR right to erasure: anonymize PII while keeping aggregate stats
     * (conversations, messages, satisfaction) for analytics integrity.
     */
    @Transactional
    public CustomerProfileResponse anonymizeCustomerProfile(Long id, Long tenantId) {
        CustomerProfile profile = customerProfileRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Customer profile not found with id: " + id));

        if (!profile.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Access denied: Customer profile does not belong to tenant");
        }

        profile.setName("Deleted User");
        profile.setEmail(null);
        profile.setPhone(null);
        profile.setAvatarUrl(null);
        profile.setCustomAttributes(null);
        profile.setTags(null);
        profile.setPreferredLanguage(null);
        profile.setTimezone(null);
        // Pseudonymize externalId to break re-linkage while keeping uniqueness
        profile.setExternalId("anon-" + id);

        // Erase free-text PII: agent notes are deleted, feedback comments scrubbed
        // (ratings/types kept for aggregate analytics).
        List<CustomerNote> notes = customerNoteRepository
                .findByTenantIdAndCustomerProfileIdAndIsDeletedFalseOrderByCreatedAtDesc(tenantId, id);
        if (!notes.isEmpty()) {
            customerNoteRepository.deleteAll(notes);
        }
        List<Feedback> feedbackList = feedbackRepository.findByCustomerProfileIdAndTenantId(id, tenantId);
        for (Feedback fb : feedbackList) {
            fb.setComment(null);
            fb.setAdminResponse(null);
        }
        if (!feedbackList.isEmpty()) {
            feedbackRepository.saveAll(feedbackList);
        }

        CustomerProfile saved = customerProfileRepository.save(profile);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "CUSTOMER_PROFILE_ANONYMIZED", "customerProfileId=" + id + " (GDPR erasure)");
        log.info("Customer profile anonymized (GDPR) with id: {}", id);
        return toDto(saved);
    }

    /**
     * Export toàn bộ customer profiles của tenant ra CSV (Epic 2.6).
     */
    @Transactional(readOnly = true)
    public String exportAllCustomersCsv(Long tenantId) {
        List<CustomerProfile> profiles = customerProfileRepository.findByTenantId(tenantId);
        StringBuilder sb = new StringBuilder();
        sb.append("id,externalId,name,email,phone,status,tier,pipelineStage,preferredLanguage,timezone,createdAt\n");
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (CustomerProfile p : profiles) {
            sb.append(p.getId()).append(',')
              .append(csv(p.getExternalId())).append(',')
              .append(csv(p.getName())).append(',')
              .append(csv(p.getEmail())).append(',')
              .append(csv(p.getPhone())).append(',')
              .append(csv(p.getStatus() != null ? p.getStatus().name() : "")).append(',')
              .append(csv(p.getTier() != null ? p.getTier().name() : "")).append(',')
              .append(csv(p.getPipelineStage() != null ? p.getPipelineStage().name() : "")).append(',')
              .append(csv(p.getPreferredLanguage())).append(',')
              .append(csv(p.getTimezone())).append(',')
              .append(p.getCreatedAt() != null ? p.getCreatedAt().format(fmt) : "").append('\n');
        }
        return sb.toString();
    }

    private String csv(String v) {
        if (v == null) return "";
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return '"' + v.replace("\"", "\"\"") + '"';
        }
        return v;
    }

    /**
     * GDPR right of access: export all data held for a customer profile.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> exportCustomerData(Long id, Long tenantId) {
        CustomerProfile profile = customerProfileRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Customer profile not found with id: " + id));

        if (!profile.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Access denied: Customer profile does not belong to tenant");
        }

        List<Feedback> feedback = feedbackRepository.findByCustomerProfileIdAndTenantId(id, tenantId);
        List<CustomerNote> notes = customerNoteRepository
                .findByTenantIdAndCustomerProfileIdAndIsDeletedFalseOrderByCreatedAtDesc(tenantId, id);

        // GDPR right of access: include conversations + messages linked via
        // externalId ↔ externalUserId (same link as CustomerTimelineService).
        List<Map<String, Object>> conversationsExport = new java.util.ArrayList<>();
        if (profile.getExternalId() != null) {
            List<Conversation> conversations = conversationRepository
                    .findByExternalUserIdAndTenantId(profile.getExternalId(), tenantId);
            for (Conversation c : conversations) {
                Map<String, Object> convEntry = new HashMap<>();
                convEntry.put("id", c.getId());
                convEntry.put("status", c.getStatus());
                convEntry.put("channel", c.getChannel());
                convEntry.put("language", c.getLanguage());
                convEntry.put("createdAt", c.getCreatedAt());
                convEntry.put("resolutionTime", c.getResolutionTime());
                List<Message> msgs = messageRepository
                        .findByConversationIdAndTenantIdOrderByCreatedAtAsc(c.getId(), tenantId);
                convEntry.put("messages", msgs.stream().map(m -> {
                    Map<String, Object> mm = new HashMap<>();
                    mm.put("id", m.getId());
                    mm.put("sender", m.getSender());
                    mm.put("content", m.getContent());
                    mm.put("createdAt", m.getCreatedAt());
                    return mm;
                }).collect(Collectors.toList()));
                conversationsExport.add(convEntry);
            }
        }

        Map<String, Object> export = new HashMap<>();
        export.put("profile", toDto(profile));
        export.put("feedback", feedback);
        export.put("notes", notes);
        export.put("conversations", conversationsExport);
        export.put("exportedAt", DateUtils.nowUtcLocalDateTime().toString());
        log.info("Customer data exported (GDPR) for profile id: {}", id);
        return export;
    }

    @Transactional
    public void updateConversationStats(Long customerProfileId, Long tenantId, Integer messageCount, Integer responseTimeSeconds) {
        CustomerProfile profile = customerProfileRepository.findById(customerProfileId)
                .orElseThrow(() -> new IllegalArgumentException("Customer profile not found with id: " + customerProfileId));

        if (!profile.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Access denied: Customer profile does not belong to tenant");
        }

        profile.setLastContactAt(DateUtils.nowUtcLocalDateTime());
        profile.setTotalConversations(profile.getTotalConversations() + 1);
        profile.setTotalMessages(profile.getTotalMessages() + (messageCount != null ? messageCount : 0));

        if (responseTimeSeconds != null) {
            int currentAvg = profile.getAvgResponseTimeSeconds() != null ? profile.getAvgResponseTimeSeconds() : 0;
            int totalConv = profile.getTotalConversations();
            profile.setAvgResponseTimeSeconds((currentAvg * (totalConv - 1) + responseTimeSeconds) / totalConv);
        }

        customerProfileRepository.save(profile);
    }

    private CustomerProfileResponse toDto(CustomerProfile profile) {
        return customerProfileMapper.toResponse(profile);
    }
}
