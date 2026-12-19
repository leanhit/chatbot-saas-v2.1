package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.*;
import com.chatbot.core.customer.mapper.FeedbackMapper;
import com.chatbot.core.customer.model.Feedback;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.customer.repository.FeedbackRepository;
import com.chatbot.core.message.store.repository.ConversationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final ConversationRepository conversationRepository;
    private final CustomerSegmentationService customerSegmentationService;
    private final FeedbackMapper feedbackMapper;

    public FeedbackResponse createFeedback(CreateFeedbackRequest request, Long tenantId) {
        log.info("Creating feedback for customerProfileId: {}, tenantId: {}", request.customerProfileId(), tenantId);

        // Phase 4: validate linked entities belong to this tenant
        if (request.customerProfileId() != null
                && !customerProfileRepository.existsByIdAndTenantId(request.customerProfileId(), tenantId)) {
            throw new IllegalArgumentException("Customer profile not found for tenant: " + request.customerProfileId());
        }
        if (request.conversationId() != null
                && conversationRepository.findByIdAndTenantId(request.conversationId(), tenantId).isEmpty()) {
            throw new IllegalArgumentException("Conversation not found for tenant: " + request.conversationId());
        }

        Feedback feedback = Feedback.builder()
                .customerProfileId(request.customerProfileId())
                .conversationId(request.conversationId())
                .type(request.type() != null ? Feedback.FeedbackType.valueOf(request.type()) : Feedback.FeedbackType.GENERAL)
                .source(request.source() != null ? Feedback.FeedbackSource.valueOf(request.source()) : Feedback.FeedbackSource.WEBCHAT)
                .rating(request.rating())
                .comment(request.comment())
                .category(request.category())
                .isAnonymous(request.isAnonymous() != null ? request.isAnonymous() : false)
                .submittedAt(DateUtils.nowUtcLocalDateTime())
                .status(Feedback.FeedbackStatus.PENDING)
                .build();

        feedback.setTenantId(tenantId);

        Feedback saved = feedbackRepository.save(feedback);
        log.info("Feedback created with id: {}", saved.getId());

        if (saved.getCustomerProfileId() != null) {
            updateCustomerSatisfactionScore(saved.getCustomerProfileId(), tenantId);
        }
        return toDto(saved);
    }

    public FeedbackResponse getFeedbackById(Long id, Long tenantId) {
        Feedback feedback = feedbackRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Feedback not found with id: " + id));

        if (!feedback.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Access denied: Feedback does not belong to tenant");
        }

        return toDto(feedback);
    }

    public List<FeedbackResponse> getAllFeedback(Long tenantId) {
        List<Feedback> feedbackList = feedbackRepository.findByTenantId(tenantId);
        return feedbackList.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<FeedbackResponse> getFeedbackByCustomerProfile(Long customerProfileId, Long tenantId) {
        List<Feedback> feedbackList = feedbackRepository.findByCustomerProfileIdAndTenantId(customerProfileId, tenantId);
        return feedbackList.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<FeedbackResponse> getFeedbackByConversation(Long conversationId, Long tenantId) {
        List<Feedback> feedbackList = feedbackRepository.findByConversationIdAndTenantId(conversationId, tenantId);
        return feedbackList.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<FeedbackResponse> getFeedbackByStatus(Long tenantId, String status) {
        List<Feedback> feedbackList = feedbackRepository.findByTenantIdAndStatus(
                tenantId, Feedback.FeedbackStatus.valueOf(status));
        return feedbackList.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<FeedbackResponse> getFeedbackByType(Long tenantId, String type) {
        List<Feedback> feedbackList = feedbackRepository.findByTenantIdAndType(
                tenantId, Feedback.FeedbackType.valueOf(type));
        return feedbackList.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<FeedbackResponse> getFeedbackByDateRange(Long tenantId, LocalDateTime startDate, LocalDateTime endDate) {
        List<Feedback> feedbackList = feedbackRepository.findByTenantIdAndSubmittedAtBetween(tenantId, startDate, endDate);
        return feedbackList.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<FeedbackResponse> getRecentFeedback(Long tenantId, int limit) {
        List<Feedback> feedbackList = feedbackRepository.findByTenantIdOrderBySubmittedAtDesc(tenantId);
        return feedbackList.stream()
                .limit(limit)
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public FeedbackResponse updateFeedback(Long id, UpdateFeedbackRequest request, Long tenantId, String reviewedBy) {
        Feedback feedback = feedbackRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Feedback not found with id: " + id));

        if (!feedback.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Access denied: Feedback does not belong to tenant");
        }

        if (request.status() != null) {
            feedback.setStatus(Feedback.FeedbackStatus.valueOf(request.status()));
            if ("REVIEWED".equals(request.status()) || "RESPONDED".equals(request.status())) {
                feedback.setReadAt(DateUtils.nowUtcLocalDateTime());
                feedback.setReviewedBy(reviewedBy);
            }
        }

        if (request.adminResponse() != null) {
            feedback.setAdminResponse(request.adminResponse());
            feedback.setResponseAt(DateUtils.nowUtcLocalDateTime());
            if (feedback.getStatus() == Feedback.FeedbackStatus.REVIEWED) {
                feedback.setStatus(Feedback.FeedbackStatus.RESPONDED);
            }
        }

        Feedback saved = feedbackRepository.save(feedback);
        log.info("Feedback updated with id: {}", saved.getId());
        return toDto(saved);
    }

    @Transactional
    public void deleteFeedback(Long id, Long tenantId) {
        Feedback feedback = feedbackRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Feedback not found with id: " + id));

        if (!feedback.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Access denied: Feedback does not belong to tenant");
        }

        feedbackRepository.delete(feedback);
        log.info("Feedback deleted with id: {}", id);

        if (feedback.getCustomerProfileId() != null) {
            updateCustomerSatisfactionScore(feedback.getCustomerProfileId(), tenantId);
        }
    }

    @Transactional
    public void updateCustomerSatisfactionScore(Long customerProfileId, Long tenantId) {
        List<Feedback> feedbackList = feedbackRepository.findByCustomerProfileIdAndTenantId(customerProfileId, tenantId);

        double avgRating = feedbackList.stream()
                .filter(f -> f.getRating() != null)
                .mapToInt(Feedback::getRating)
                .average()
                .orElse(0.0);

        customerProfileRepository.findByIdAndTenantId(customerProfileId, tenantId).ifPresent(profile -> {
            profile.setSatisfactionScore(Math.round(avgRating * 100.0) / 100.0);
            customerProfileRepository.save(profile);
            log.info("Updated satisfaction score for customerProfileId {}: {}", customerProfileId, avgRating);
            customerSegmentationService.recalculateTier(customerProfileId, tenantId, false);
        });
    }

    private FeedbackResponse toDto(Feedback feedback) {
        return feedbackMapper.toResponse(feedback);
    }
}
