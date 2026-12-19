package com.chatbot.core.message.store.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageSendRequestValidationTest {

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
    void requestRequiresValidConversationAndMessageFields() {
        MessageSendRequest request = new MessageSendRequest(0L, " ", " ", null, null);

        var violations = validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("conversationId")));
        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("sender")));
        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("content")));
    }
}
