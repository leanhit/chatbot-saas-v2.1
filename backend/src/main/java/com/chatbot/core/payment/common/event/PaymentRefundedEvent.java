package com.chatbot.core.payment.common.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
public class PaymentRefundedEvent extends ApplicationEvent {
    private final String referenceCode;
    private final Long userId;
    private final Long tenantId;
    private final BigDecimal amount;
    private final String currency;
    private final String reason;
    private final LocalDateTime refundedAt;

    public PaymentRefundedEvent(
            Object source,
            String referenceCode,
            Long userId,
            Long tenantId,
            BigDecimal amount,
            String currency,
            String reason,
            LocalDateTime refundedAt) {
        super(source);
        this.referenceCode = referenceCode;
        this.userId = userId;
        this.tenantId = tenantId;
        this.amount = amount;
        this.currency = currency;
        this.reason = reason;
        this.refundedAt = refundedAt;
    }
}
