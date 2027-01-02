package com.chatbot.core.payment.common.port;

public interface PaymentTenantAccessPort {

    boolean isOwner(Long tenantId, String userEmail);

    boolean isCurrentUserTenantOwner(Long tenantId);
}
