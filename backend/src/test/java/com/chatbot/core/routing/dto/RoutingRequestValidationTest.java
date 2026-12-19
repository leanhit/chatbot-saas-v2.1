package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.EscalationRule;
import com.chatbot.core.routing.model.RoutingRule;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoutingRequestValidationTest {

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
    void routingRuleRequiresNameTypePriorityAndTarget() {
        CreateRoutingRuleRequest request = CreateRoutingRuleRequest.builder().build();

        var violations = validator.validate(request);

        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("name")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("ruleType")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("priority")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("targetType")));
    }

    @Test
    void escalationRuleRequiresNameTypeActionAndPriority() {
        CreateEscalationRuleRequest request = CreateEscalationRuleRequest.builder().build();

        var violations = validator.validate(request);

        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("name")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("triggerType")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("escalationAction")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("priority")));
    }

    @Test
    void routingRequestDefaultsDoNotOverrideExplicitBooleans() {
        CreateRoutingRuleRequest routing = CreateRoutingRuleRequest.builder()
                .isActive(false)
                .isDefault(true)
                .build();
        CreateEscalationRuleRequest escalation = CreateEscalationRuleRequest.builder()
                .escalateToSupervisor(true)
                .notifySupervisor(false)
                .isActive(false)
                .build();

        assertFalse(routing.isActive());
        assertTrue(routing.isDefault());
        assertTrue(escalation.escalateToSupervisor());
        assertFalse(escalation.notifySupervisor());
        assertFalse(escalation.isActive());
    }
}
