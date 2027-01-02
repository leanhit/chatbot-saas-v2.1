package com.chatbot.core.membership.adapter;

import com.chatbot.core.membership.service.TenantMembershipFacade;
import com.chatbot.core.user.port.TenantMembershipPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserMembershipAdapter implements TenantMembershipPort {

    private final TenantMembershipFacade membershipFacade;

    @Override
    public boolean isActiveMember(Long tenantId, Long userId) {
        return membershipFacade.isActiveMember(tenantId, userId);
    }

    @Override
    public void cancelJoinRequest(Long requestId, Long userId, String userEmail) {
        membershipFacade.cancelJoinRequest(requestId, userId, userEmail);
    }
}
