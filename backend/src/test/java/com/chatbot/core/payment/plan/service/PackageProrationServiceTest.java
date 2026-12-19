package com.chatbot.core.payment.plan.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class PackageProrationServiceTest {

    private final PackageProrationService service = new PackageProrationService();

    @Test
    void calculatesRemainingPeriodProration() {
        PackageProrationService.ProrationResult result = service.calculate(
                new BigDecimal("300000"),
                new BigDecimal("900000"),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 1, 16));

        assertEquals(31, result.billingDays());
        assertEquals(16, result.remainingDays());
        assertEquals(new BigDecimal("464516.13"), result.upgradeCharge());
        assertEquals(new BigDecimal("154838.71"), result.unusedCredit());
        assertEquals(new BigDecimal("309677.42"), result.netCharge());
    }

    @Test
    void downgradeNeverProducesNegativeNetCharge() {
        PackageProrationService.ProrationResult result = service.calculate(
                new BigDecimal("900000"),
                new BigDecimal("300000"),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 1, 16));

        assertEquals(BigDecimal.ZERO.setScale(2), result.netCharge());
    }

    @Test
    void rejectsTodayOutsidePeriod() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calculate(BigDecimal.TEN, BigDecimal.valueOf(20),
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2026, 2, 1),
                        LocalDate.of(2025, 12, 31)));
    }
}
