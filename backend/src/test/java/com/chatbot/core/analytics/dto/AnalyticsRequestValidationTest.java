package com.chatbot.core.analytics.dto;

import com.chatbot.core.analytics.model.CustomReport;
import com.chatbot.core.analytics.model.FunnelStage;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AnalyticsRequestValidationTest {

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
    void customReportRequiresNameAndTypeAndBoundsDateRange() {
        CustomReportRequest request = new CustomReportRequest(
                " ", null, null, 366, null);

        var violations = validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("name")));
        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("reportType")));
        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("dateRangeDays")));
    }

    @Test
    void funnelStageRequiresNameOrderAndMatchType() {
        FunnelStageRequest request = new FunnelStageRequest(
                null, -1, null, null, null);

        var violations = validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("name")));
        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("stageOrder")));
        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("matchType")));
    }

    @Test
    void reportScheduleRequiresCronExpression() {
        ReportScheduleRequest request = new ReportScheduleRequest(null, " ", null);

        assertTrue(validator.validate(request).stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("cronExpression")));
    }
}
