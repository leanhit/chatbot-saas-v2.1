package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.CustomerResponse;
import com.chatbot.core.customer.dto.CustomerStatsResponse;
import com.chatbot.core.customer.port.ChannelCustomerProfile;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class CustomerLegacyMapper {

    public CustomerResponse toResponse(ChannelCustomerProfile user) {
        if (user == null) {
            return null;
        }
        String status = user.completed() ? "COMPLETED" : "PENDING";
        LocalDateTime updateTime = user.updatedAt();
        String displayName = user.displayName() != null
                ? user.displayName()
                : "Customer " + user.externalId().substring(0, Math.min(6, user.externalId().length()));

        return new CustomerResponse(
                user.externalId(),
                displayName,
                user.profilePicture(),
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
