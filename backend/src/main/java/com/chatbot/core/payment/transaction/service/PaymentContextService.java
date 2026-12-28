package com.chatbot.core.payment.transaction.service;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.user.repository.UserRepository;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.user.model.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletRequest;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentContextService {
    private final UserRepository userRepository;
    private final TenantMemberRepository tenantMemberRepository;

    /**
     * Extract user ID from UserDetails
     */
    public Long extractUserId(UserDetails userDetails) {
        if (userDetails == null || userDetails.getUsername() == null) {
            throw new InsufficientPermissionException("User authentication is required");
        }
        return extractUserId(userDetails.getUsername());
    }

    public Long extractUserId(String username) {
        if (username == null || username.isBlank()) {
            throw new InsufficientPermissionException("User authentication is required");
        }
        User user = userRepository.findByEmail(username)
            .orElseThrow(() -> new InsufficientPermissionException("Authenticated user was not found"));
        return user.getId();
    }

    /**
     * Extract tenant ID from HTTP request
     */
    public Long extractTenantId(HttpServletRequest request) {
        return TenantContext.getTenantId();
    }

    /**
     * Validate that user has access to the tenant
     */
    public void validateTenantAccess(Long userId, Long tenantId) {
        if (tenantId == null) {
            throw new InsufficientPermissionException("Tenant context is required");
        }
        if (userId == null) {
            throw new InsufficientPermissionException("User authentication is required");
        }
        boolean active = tenantMemberRepository
            .existsByTenant_IdAndUserIdAndStatus(tenantId, userId, MembershipStatus.ACTIVE);
        if (!active) {
            throw new InsufficientPermissionException("User does not belong to this tenant");
        }
    }
}
