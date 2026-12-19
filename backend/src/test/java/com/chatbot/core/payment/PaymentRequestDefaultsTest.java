package com.chatbot.core.payment;

import com.chatbot.core.license.dto.CreateLicenseRequest;
import com.chatbot.core.payment.plan.dto.DiscountRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentRequestDefaultsTest {

    @Test
    void licenseRequestDefaultsActiveOnlyWhenValueIsMissing() {
        assertTrue(CreateLicenseRequest.builder().isActive(null).build().isActive());
        assertFalse(CreateLicenseRequest.builder().isActive(false).build().isActive());
    }

    @Test
    void discountRequestDefaultsActiveOnlyWhenValueIsMissing() {
        assertTrue(discountRequest(null).isActive());
        assertFalse(discountRequest(false).isActive());
    }

    private DiscountRequest discountRequest(Boolean isActive) {
        return new DiscountRequest(
                "SAVE", "Save offer", null, BigDecimal.ONE, BigDecimal.ZERO,
                null, null, null, isActive, null, null, null, null);
    }
}
