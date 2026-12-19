package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.CustomerResponse;
import com.chatbot.core.customer.dto.CustomerStatsResponse;
import com.chatbot.spokes.facebook.user.model.FacebookUser;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class CustomerLegacyMapper {

    public CustomerResponse toResponse(FacebookUser user) {
        if (user == null) {
            return null;
        }
        String status = user.getOdooPartnerId() != null ? "COMPLETED" : "PENDING";
        LocalDateTime updateTime = user.getUpdatedAt() != null
                ? user.getUpdatedAt()
                : user.getLastInteraction() != null
                    ? user.getLastInteraction()
                    : user.getCreatedAt();
        String displayName = user.getName() != null
                ? user.getName()
                : "Customer " + user.getPsid().substring(0, Math.min(6, user.getPsid().length()));

        return new CustomerResponse(
                user.getPsid(),
                displayName,
                user.getProfilePic(),
                null,
                null,
                0,
                status,
                updateTime
        );
    }

    public CustomerStatsResponse toStatsResponse(long total, long pending, long completed, long capturedPhones) {
        return new CustomerStatsResponse(total, pending, completed, capturedPhones);
    }
}
