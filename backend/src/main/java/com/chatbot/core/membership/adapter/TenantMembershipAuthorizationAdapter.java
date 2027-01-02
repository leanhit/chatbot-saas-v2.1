package com.chatbot.core.membership.adapter;

import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.tenant.port.TenantMembershipAuthorizationPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TenantMembershipAuthorizationAdapter implements TenantMembershipAuthorizationPort {

    private final TenantMemberRepository tenantMemberRepository;

    @Override
    public boolean isActiveMember(Long tenantId, Long userId) {
        return tenantMemberRepository.existsByTenantIdAndUserIdAndStatus(
                tenantId, userId, MembershipStatus.ACTIVE);
    }

    @Override
    public boolean isOwner(Long tenantId, Long userId) {
        return findActiveMember(tenantId, userId)
                .map(member -> member.getRole() == TenantRole.OWNER)
                .orElse(false);
    }

    @Override
    public boolean isOwnerOrEditor(Long tenantId, Long userId) {
        return tenantMemberRepository.hasAnyRole(
                tenantId, userId, List.of(TenantRole.OWNER, TenantRole.EDITOR));
    }

    @Override
    public boolean canAssignRole(Long tenantId, Long userId, boolean targetIsOwner) {
        return findActiveMember(tenantId, userId)
                .map(member -> member.getRole() == TenantRole.OWNER
                        && !targetIsOwner)
                .orElse(false);
    }

    private Optional<TenantMember> findActiveMember(Long tenantId, Long userId) {
        return tenantMemberRepository.findByTenantIdAndUserIdAndStatus(
                tenantId, userId, MembershipStatus.ACTIVE);
    }
}
