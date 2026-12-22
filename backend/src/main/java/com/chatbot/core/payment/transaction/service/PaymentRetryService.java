package com.chatbot.core.payment.transaction.service;

import com.chatbot.core.payment.common.audit.PaymentAuditLog.AuditAction;
import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.transaction.exception.PaymentNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import com.chatbot.core.payment.transaction.dto.DepositRequest;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentRetryService {

    private final SimplePaymentRepository paymentRepository;
    private final PaymentAuditService paymentAuditService;
    private final SimplePaymentService simplePaymentService;

    @Transactional("paymentTransactionManager")
    public DepositResponse retryPayment(String referenceCode, Long userId, Long tenantId) {
        log.info("🔄 Retrying payment: {}", referenceCode);

        SimplePayment originalPayment = paymentRepository.findByReferenceCodeAndTenantId(referenceCode, tenantId)
                .orElseThrow(() -> new PaymentNotFoundException(referenceCode));

        if (originalPayment.getStatus() != PaymentStatus.FAILED && 
            originalPayment.getStatus() != PaymentStatus.EXPIRED &&
            originalPayment.getStatus() != PaymentStatus.CANCELLED) {
            throw new IllegalStateException("Only failed, expired, or cancelled payments can be retried");
        }

        DepositRequest request = DepositRequest.builder()
            .amount(originalPayment.getAmount())
            .currency(originalPayment.getCurrency())
            .description(originalPayment.getDescription())
            .targetPackageId(originalPayment.getTargetPackageId())
            .build();
        DepositResponse response = simplePaymentService.createDeposit(request, userId, tenantId);
        log.info("✅ Payment retry created new reference: {}", response.getReferenceCode());

        // Log audit
        paymentAuditService.logPaymentAction(
            response.getReferenceCode(),
            userId,
            tenantId,
            AuditAction.PAYMENT_RETRIED,
            null,
            "PENDING",
            originalPayment.getAmount(),
            "Retry created from payment " + referenceCode,
            null
        );

        return response;
    }
}
