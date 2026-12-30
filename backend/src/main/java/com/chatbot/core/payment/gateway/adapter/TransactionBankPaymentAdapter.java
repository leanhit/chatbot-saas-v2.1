package com.chatbot.core.payment.gateway.adapter;

import com.chatbot.core.payment.gateway.port.BankPaymentPort;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Adapter bridging gateway bank-webhook needs to transaction payment storage.
 * This is the single allowed gateway -> transaction dependency point.
 */
@Component
@RequiredArgsConstructor
public class TransactionBankPaymentAdapter implements BankPaymentPort {

    private final SimplePaymentRepository paymentRepository;
    private final SimplePaymentService simplePaymentService;

    @Override
    public Optional<BankPaymentInfo> findByReference(String referenceCode) {
        return paymentRepository.findByReferenceCode(referenceCode)
                .map(this::toInfo);
    }

    @Override
    public boolean completePayment(String referenceCode, String bankTransactionId) {
        return simplePaymentService.completePayment(referenceCode, bankTransactionId);
    }

    private BankPaymentInfo toInfo(SimplePayment payment) {
        return new BankPaymentInfo(
                payment.getAmount(),
                payment.getStatus() == PaymentStatus.COMPLETED,
                payment.getBankTransactionId());
    }
}
