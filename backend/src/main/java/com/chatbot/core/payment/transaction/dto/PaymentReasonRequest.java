package com.chatbot.core.payment.transaction.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;

public class PaymentReasonRequest {

    private String reason;
    private boolean reasonPresent;

    public String reason() {
        return reason;
    }

    @JsonIgnore
    public boolean reasonPresent() {
        return reasonPresent;
    }

    @JsonSetter("reason")
    public void setReason(String reason) {
        this.reason = reason;
        this.reasonPresent = true;
    }
}
