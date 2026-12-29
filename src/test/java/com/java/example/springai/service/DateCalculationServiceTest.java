package com.java.example.springai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Offline unit tests for the typed working-day calculator.
 *
 * No Spring context, no model, no API key: these run on plain JUnit and must
 * pass on every commit and in CI.
 */
class DateCalculationServiceTest {

    private final DateCalculationService service = new DateCalculationService();

    @Test
    void countsFiveWorkingDaysInAFullWeekdayWeek() {
        WorkingDaysResult result = service.countWorkingDays("2026-01-05", "2026-01-09"); // Mon-Fri
        assertTrue(result.valid(), () -> "unexpected error: " + result.error());
        assertEquals(5, result.workingDays());
    }

    @Test
    void weekendOnlyRangeHasZeroWorkingDays() {
        WorkingDaysResult result = service.countWorkingDays("2026-01-03", "2026-01-04"); // Sat, Sun
        assertTrue(result.valid());
        assertEquals(0, result.workingDays());
    }

    @Test
    void singleWeekdayCountsAsOneWorkingDay() {
        WorkingDaysResult result = service.countWorkingDays("2026-01-05", "2026-01-05"); // Mon
        assertTrue(result.valid());
        assertEquals(1, result.workingDays());
    }

    /** Regression: policy excludes public holidays; 2026-01-01 (Thu) is a fixture holiday. */
    @Test
    void publicHolidayIsExcludedPerPolicy() {
        WorkingDaysResult result = service.countWorkingDays("2026-01-01", "2026-01-05");
        assertTrue(result.valid());
        assertEquals(2, result.workingDays());
    }

    @Test
    void reversedRangeIsRejected() {
        WorkingDaysResult result = service.countWorkingDays("2026-01-09", "2026-01-05");
        assertFalse(result.valid());
        assertTrue(result.error().toLowerCase().contains("invalid"),
                () -> "expected an invalid-range error but got: " + result.error());
    }

    @Test
    void impossibleDateIsRejectedCleanly() {
        WorkingDaysResult result = service.countWorkingDays("2026-02-30", "2026-03-02");
        assertFalse(result.valid(), "unparseable dates must not throw out of the service");
        assertTrue(result.error().toLowerCase().contains("invalid"),
                () -> "expected an invalid-date error but got: " + result.error());
    }
}
