package com.chatbot.core.payment.transaction.port;

import java.math.BigDecimal;
import java.util.Optional;

public interface PaymentGatewayPort {
    String generateQRCode(BigDecimal amount, String referenceCode, String description);

    BankInfo getBankInfo();

    Optional<CompletedBankTransaction> findCompletedTransactionByReference(String referenceCode);

    record CompletedBankTransaction(
            String transactionId,
            String referenceCode,
            BigDecimal amount,
            String description,
            String status) {
    }

    record BankInfo(
            String bankName,
            String accountNumber,
            String accountName,
            String branch) {
    }
}
