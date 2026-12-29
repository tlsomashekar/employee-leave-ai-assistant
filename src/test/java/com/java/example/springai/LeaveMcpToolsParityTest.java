package com.java.example.springai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.java.example.springai.service.BalanceResult;
import com.java.example.springai.service.DateCalculationService;
import com.java.example.springai.service.EmployeeService;
import com.java.example.springai.service.LeavePolicyService;
import com.java.example.springai.service.WorkingDaysResult;

/**
 * Offline parity tests: the MCP adapter and the local tools must return
 * identical results for identical inputs, because both now delegate to the
 * same shared services. This pins the invariant that killed the duplicated
 * balance switch.
 *
 * No Spring context, no model, no API key, no MCP transport.
 */
class LeaveMcpToolsParityTest {

    private final EmployeeService employeeService = new EmployeeService();
    private final LeavePolicyService leavePolicyService = new LeavePolicyService();
    private final DateCalculationService dateCalculationService = new DateCalculationService();

    private final LeaveMcpTools mcpTools =
            new LeaveMcpTools(employeeService, leavePolicyService, dateCalculationService);

    @Test
    void balanceParityForKnownEmployeesAndNormalization() {
        for (String name : new String[] {"John", " JOHN ", "mary", "Alex"}) {
            assertEquals(employeeService.getEmployeeLeaveBalance(name),
                    mcpTools.getLeaveBalance(name),
                    () -> "MCP result diverged from the shared service for input: " + name);
        }
    }

    @Test
    void unknownAndBlankEmployeesAreNotFoundNotInvented() {
        for (String name : new String[] {"Peter", "", "   ", null}) {
            BalanceResult result = mcpTools.getLeaveBalance(name);
            assertNotNull(result);
            assertFalse(result.found(), () -> "expected not-found for: " + name);
        }
    }

    @Test
    void workingDaysParityIncludingHolidayAndInvalidRanges() {
        for (String[] range : new String[][] {
                {"2026-01-05", "2026-01-09"}, // Mon-Fri = 5
                {"2026-01-01", "2026-01-05"}, // fixture holiday = 2
                {"2026-01-03", "2026-01-04"}, // weekend = 0
                {"2026-01-09", "2026-01-05"}, // reversed = invalid
                {"2026-02-30", "2026-03-02"}}) { // impossible = invalid
            assertEquals(dateCalculationService.countWorkingDays(range[0], range[1]),
                    mcpTools.countWorkingDays(range[0], range[1]),
                    () -> "MCP result diverged for range: " + range[0] + ".." + range[1]);
        }
    }

    @Test
    void policyIsExposedAndNonEmpty() {
        assertTrue(mcpTools.getLeavePolicy().contains("18 annual leave days"));
        assertNotNull(leavePolicyService.getLeavePolicy());
    }
}
