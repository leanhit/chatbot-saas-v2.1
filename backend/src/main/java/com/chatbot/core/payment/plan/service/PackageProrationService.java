package com.chatbot.core.payment.plan.service;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Service
public class PackageProrationService {

    public record ProrationResult(
            BigDecimal unusedCredit,
            BigDecimal upgradeCharge,
            BigDecimal netCharge,
            long remainingDays,
            long billingDays
    ) {}

    public ProrationResult calculate(
            BigDecimal currentMonthlyPrice,
            BigDecimal targetMonthlyPrice,
            LocalDate periodStart,
            LocalDate periodEnd,
            LocalDate today) {
        if (currentMonthlyPrice == null || targetMonthlyPrice == null
                || periodStart == null || periodEnd == null || today == null) {
            throw new IllegalArgumentException("Proration inputs are required");
        }
        if (!periodEnd.isAfter(periodStart)) {
            throw new IllegalArgumentException("Period end must be after period start");
        }
        if (today.isBefore(periodStart) || today.isAfter(periodEnd)) {
            throw new IllegalArgumentException("Today must be within the billing period");
        }

        long billingDays = ChronoUnit.DAYS.between(periodStart, periodEnd);
        long elapsedDays = ChronoUnit.DAYS.between(periodStart, today);
        long remainingDays = Math.max(0, billingDays - elapsedDays);

        BigDecimal dailyCurrent = currentMonthlyPrice.divide(
                BigDecimal.valueOf(billingDays), 6, RoundingMode.HALF_UP);
        BigDecimal dailyTarget = targetMonthlyPrice.divide(
                BigDecimal.valueOf(billingDays), 6, RoundingMode.HALF_UP);
        BigDecimal unusedCredit = dailyCurrent.multiply(BigDecimal.valueOf(remainingDays))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal upgradeCharge = dailyTarget.multiply(BigDecimal.valueOf(remainingDays))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal netCharge = upgradeCharge.subtract(unusedCredit)
                .max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        return new ProrationResult(unusedCredit, upgradeCharge, netCharge,
                remainingDays, billingDays);
    }
}
