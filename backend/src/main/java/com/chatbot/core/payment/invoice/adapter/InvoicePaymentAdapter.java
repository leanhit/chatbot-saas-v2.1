package com.chatbot.core.payment.invoice.adapter;

import com.chatbot.core.payment.invoice.port.InvoicePaymentPort;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class InvoicePaymentAdapter implements InvoicePaymentPort {

    private final SimplePaymentRepository paymentRepository;

    @Override
    public Optional<PaymentSnapshot> findByReferenceCode(String referenceCode) {
        return paymentRepository.findByReferenceCodeWithLock(referenceCode)
                .map(payment -> new PaymentSnapshot(
                        payment.getId(),
                        payment.getUserId(),
                        payment.getTenantId(),
                        payment.getAmount(),
                        payment.getStatus().name()));
    }
}
