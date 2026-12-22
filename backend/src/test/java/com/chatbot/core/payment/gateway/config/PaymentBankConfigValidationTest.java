package com.chatbot.core.payment.gateway.config;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PaymentBankConfigValidationTest {
    private static Validator validator;
    private static ValidatorFactory validatorFactory;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void defaultConfigurationIsValid() {
        assertTrue(validator.validate(new PaymentBankConfig()).isEmpty());
    }

    @Test
    void rejectsMalformedAccountNumberAndBankBin() {
        PaymentBankConfig config = new PaymentBankConfig();
        config.setAccountNumber("12 34");
        config.setBankBin("97041X");

        assertFalse(validator.validate(config).isEmpty());
    }
}
