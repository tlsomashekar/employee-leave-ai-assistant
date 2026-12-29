package com.java.example.springai.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Offline unit tests for the working-day calculator.
 *
 * No Spring context, no model, no API key: these run on plain JUnit and must
 * pass (or fail for a documented reason) on every commit and in CI.
 *
 * Two tests are EXPECTED TO FAIL until the holiday fix lands:
 *   - publicHolidayIsExcludedPerPolicy   (the policy/calendar mismatch)
 *   - impossibleDateIsRejectedCleanly    (raw DateTimeParseException today)
 *
 * That failure is the reproduction of the bug described in the handbook,
 * section 7 ("policy excludes public holidays; the calculator only excludes
 * weekends"). Fix the service minimally until the whole class is green.
 */
class DateCalculationServiceTest {

    private final DateCalculationService service = new DateCalculationService();

    @Test
    void countsFiveWorkingDaysInAFullWeekdayWeek() {
        String result = service.countWorkingDays("2026-01-05", "2026-01-09"); // Mon-Fri
        assertTrue(result.contains("5 working days"),
                () -> "expected 5 working days but got: " + result);
    }

    @Test
    void weekendOnlyRangeHasZeroWorkingDays() {
        String result = service.countWorkingDays("2026-01-03", "2026-01-04"); // Sat, Sun
        assertTrue(result.contains("0 working days"),
                () -> "expected 0 working days but got: " + result);
    }

    @Test
    void singleWeekdayCountsAsOneWorkingDay() {
        String result = service.countWorkingDays("2026-01-05", "2026-01-05"); // Mon
        assertTrue(result.contains("1 working"),
                () -> "expected 1 working day but got: " + result);
    }

    /**
     * EXPECTED TO FAIL until the fix. LeavePolicyService promises that public
     * holidays are excluded, but the calculator only excludes weekends.
     * 2026-01-01 (New Year's Day) is a Thursday: Jan 1-5 contains exactly two
     * working days once the holiday is excluded (Fri Jan 2 and Mon Jan 5).
     */
    @Test
    void publicHolidayIsExcludedPerPolicy() {
        String result = service.countWorkingDays("2026-01-01", "2026-01-05");
        assertTrue(result.contains("2 working days"),
                () -> "holiday exclusion missing - got: " + result);
    }

    @Test
    void reversedRangeIsRejected() {
        String result = service.countWorkingDays("2026-01-09", "2026-01-05");
        assertTrue(result.toLowerCase().contains("invalid"),
                () -> "expected an invalid-range result but got: " + result);
    }

    /**
     * EXPECTED TO FAIL until the fix: LocalDate.parse throws a raw
     * DateTimeParseException for 2026-02-30 today. Target behavior is a clean
     * "invalid" result, never an exception escaping to the caller.
     */
    @Test
    void impossibleDateIsRejectedCleanly() {
        String result = assertDoesNotThrow(
                () -> service.countWorkingDays("2026-02-30", "2026-03-02"),
                "unparseable dates must not throw out of the service");
        assertTrue(result.toLowerCase().contains("invalid"),
                () -> "expected an invalid-date result but got: " + result);
    }
}
