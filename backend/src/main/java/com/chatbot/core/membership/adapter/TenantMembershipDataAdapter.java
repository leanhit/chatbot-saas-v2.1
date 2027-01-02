package com.chatbot.core.membership.adapter;

import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.membership.event.MemberActivatedEvent;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.tenant.dto.TenantMembershipStatus;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.port.TenantMembershipDataPort;
import com.chatbot.core.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TenantMembershipDataAdapter implements TenantMembershipDataPort {

    private final TenantMemberRepository tenantMemberRepository;
    private final TenantRepository tenantRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public void createOwnerMembership(Long tenantId, Long userId) {
        TenantMember owner = TenantMember.builder()
                .tenant(tenantRepository.getReferenceById(tenantId))
                .userId(userId)
                .role(TenantRole.OWNER)
                .status(MembershipStatus.ACTIVE)
                .build();
        tenantMemberRepository.save(owner);
    }

    @Override
    public void publishOwnerActivated(
            Long tenantId, Long userId, String userEmail, String userName, String userAvatar) {
        eventPublisher.publishEvent(MemberActivatedEvent.builder()
                .tenantId(tenantId)
                .userId(userId)
                .userEmail(userEmail)
                .userName(userName)
                .userAvatar(userAvatar)
                .tenantRole(TenantRole.OWNER)
                .build());
    }

    @Override
    public boolean isActiveMember(Long tenantId, Long userId) {
        return tenantMemberRepository.existsByTenantIdAndUserIdAndStatus(
                tenantId, userId, MembershipStatus.ACTIVE);
    }

    @Override
    public List<Long> findTenantIdsByUserId(Long userId) {
        return tenantMemberRepository.findByUserIdWithTenant(userId).stream()
                .map(member -> member.getTenant().getId())
                .collect(Collectors.toList());
    }

    @Override
    public List<Tenant> findActiveTenantsByUserId(Long userId) {
        return tenantMemberRepository.findActiveTenantsOfUser(userId).stream()
                .map(TenantMember::getTenant)
                .sorted(Comparator.comparing(Tenant::getId))
                .collect(Collectors.toList());
    }

    @Override
    public Map<Long, TenantMembershipStatus> findStatusesByUserIdAndTenantIds(
            Long userId, List<Long> tenantIds) {
        if (tenantIds.isEmpty()) {
            return Map.of();
        }

        return tenantMemberRepository.findByUserIdAndTenantIdIn(userId, tenantIds).stream()
                .collect(Collectors.toMap(
                        member -> member.getTenant().getId(),
                        member -> toTenantMembershipStatus(member.getStatus()),
                        (first, ignored) -> first,
                        LinkedHashMap::new));
    }

    private TenantMembershipStatus toTenantMembershipStatus(MembershipStatus status) {
        return switch (status) {
            case PENDING -> TenantMembershipStatus.PENDING;
            case ACTIVE -> TenantMembershipStatus.APPROVED;
            default -> TenantMembershipStatus.NONE;
        };
    }
}
