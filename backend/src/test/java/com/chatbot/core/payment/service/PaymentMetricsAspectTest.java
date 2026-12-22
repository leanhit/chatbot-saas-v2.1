package com.chatbot.core.payment.service;

import com.chatbot.core.payment.common.metrics.PaymentMetricsAspect;
import com.chatbot.core.payment.common.metrics.PaymentMetricsService;
import io.micrometer.core.instrument.Timer;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentMetricsAspectTest {

    @Test
    void createDepositAspectDoesNotDuplicateServiceCreatedCounter() throws Throwable {
        PaymentMetricsService metricsService = mock(PaymentMetricsService.class);
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        Timer.Sample sample = mock(Timer.Sample.class);
        when(metricsService.startPaymentProcessingTimer()).thenReturn(sample);
        when(joinPoint.proceed()).thenReturn(new Object());

        new PaymentMetricsAspect(metricsService).trackCreateDeposit(joinPoint);

        verify(metricsService, never()).incrementPaymentCreated();
        verify(metricsService).stopPaymentProcessingTimer(sample);
    }

    @Test
    void falseCompletionResultDoesNotIncrementCompletedCounter() throws Throwable {
        PaymentMetricsService metricsService = mock(PaymentMetricsService.class);
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        Timer.Sample sample = mock(Timer.Sample.class);
        when(metricsService.startPaymentProcessingTimer()).thenReturn(sample);
        when(joinPoint.proceed()).thenReturn(false);

        new PaymentMetricsAspect(metricsService).trackCompletePayment(joinPoint);

        verify(metricsService, never()).incrementPaymentCompleted();
        verify(metricsService).stopPaymentProcessingTimer(sample);
    }
}
