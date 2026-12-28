package com.chatbot.core.payment.transaction.mapper;

import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import org.springframework.stereotype.Component;
import com.chatbot.core.payment.transaction.port.PaymentGatewayPort;

/**
 * Mapping SimplePayment → DepositResponse.
 */
@Component
public class DepositMapper {
    private final PaymentGatewayPort paymentGatewayPort;

    public DepositMapper() {
        this.paymentGatewayPort = null;
    }

    public DepositMapper(PaymentGatewayPort paymentGatewayPort) {
        this.paymentGatewayPort = paymentGatewayPort;
    }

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
        PaymentGatewayPort.BankInfo bank = paymentGatewayPort == null
                ? new PaymentGatewayPort.BankInfo("BIDV", "8808386879", "Le The Anh", "Ho Chi Minh City")
                : paymentGatewayPort.getBankInfo();
        response.setBankAccountNumber(bank.accountNumber());
        response.setBankAccountName(bank.accountName());
        response.setBankName(bank.bankName());

        return response;
    }
}
