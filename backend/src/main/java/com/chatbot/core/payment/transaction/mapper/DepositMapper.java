package com.chatbot.core.payment.transaction.mapper;

import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import org.springframework.stereotype.Component;

/**
 * Mapping SimplePayment → DepositResponse.
 */
@Component
public class DepositMapper {

    public DepositResponse toResponse(SimplePayment payment, String qrContent) {
        DepositResponse response = new DepositResponse();
        response.setId(payment.getId());
        response.setReferenceCode(payment.getReferenceCode());
        response.setAmount(payment.getAmount());
        response.setCurrency(payment.getCurrency());
        response.setStatus(payment.getStatus().name());
        response.setQrContent(qrContent);
        response.setExpiresAt(payment.getExpiresAt());
        response.setCreatedAt(payment.getCreatedAt());

        // Default bank info - should be configurable
        response.setBankAccountNumber("1234567890");
        response.setBankAccountName("CHATBOT SaaS");
        response.setBankName("Vietcombank");

        return response;
    }
}
