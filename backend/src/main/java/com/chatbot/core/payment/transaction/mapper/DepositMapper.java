package com.chatbot.core.payment.transaction.mapper;

import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import org.springframework.stereotype.Component;
import com.chatbot.core.payment.gateway.config.PaymentBankConfig;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Mapping SimplePayment → DepositResponse.
 */
@Component
public class DepositMapper {
    @Autowired
    private PaymentBankConfig bankConfig;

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
        response.setBankAccountNumber(bankConfig == null ? "8808386879" : bankConfig.getAccountNumber());
        response.setBankAccountName(bankConfig == null ? "Le The Anh" : bankConfig.getAccountName());
        response.setBankName(bankConfig == null ? "BIDV" : bankConfig.getBankName());

        return response;
    }
}
