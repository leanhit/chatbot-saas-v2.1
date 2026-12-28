package com.chatbot.core.payment.gateway;

import com.chatbot.core.payment.gateway.service.BankApiService;
import com.chatbot.core.payment.gateway.service.QRCodeService;
import com.chatbot.core.payment.transaction.port.PaymentGatewayPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class PaymentGatewayAdapter implements PaymentGatewayPort {

    private final QRCodeService qrCodeService;
    private final BankApiService bankApiService;

    @Override
    public String generateQRCode(BigDecimal amount, String referenceCode, String description) {
        return qrCodeService.generateQRCode(amount, referenceCode, description);
    }

    @Override
    public BankInfo getBankInfo() {
        QRCodeService.BankInfo info = qrCodeService.getBankInfo();
        return new BankInfo(
                info.getBankName(),
                info.getAccountNumber(),
                info.getAccountName(),
                info.getBranch());
    }

    @Override
    public Optional<CompletedBankTransaction> findCompletedTransactionByReference(String referenceCode) {
        return bankApiService.findCompletedTransactionByReference(referenceCode)
                .map(transaction -> new CompletedBankTransaction(
                        transaction.transactionId(),
                        transaction.referenceCode(),
                        transaction.amount(),
                        transaction.description(),
                        transaction.status()));
    }
}
