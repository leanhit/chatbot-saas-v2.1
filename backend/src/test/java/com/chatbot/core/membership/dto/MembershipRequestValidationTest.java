package com.chatbot.core.membership.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MembershipRequestValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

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
    void memberRoleUpdateRequiresRole() {
        assertTrue(validator.validate(new UpdateMemberRoleRequest(null)).stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("role")));
    }

    @Test
    void joinRequestUpdateRequiresStatus() {
        assertTrue(validator.validate(new UpdateJoinRequest(null)).stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("status")));
    }
}
