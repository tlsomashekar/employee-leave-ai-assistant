package com.java.example.springai.service;

import org.springframework.stereotype.Service;

/**
 * Deterministic eligibility rules. Inputs are typed results only — no model
 * output reaches this logic, so generated wording cannot change a decision.
 */
@Service
public class LeaveEligibilityService {

    /**
     * Assesses eligibility from typed facts. Any text passed in (employee
     * names, messages, model wording) is treated as inert data: it can only
     * select or fail a lookup, never alter the comparison.
     */
    public LeaveEligibility assess(BalanceResult balance, WorkingDaysResult workingDays) {
        if (balance == null || !balance.found()) {
            String name = balance == null ? "unknown" : balance.employee();
            return new LeaveEligibility(name, 0, 0, false, false,
                    "Employee not found: no balance record exists.");
        }
        if (workingDays == null || !workingDays.valid()) {
            String detail = workingDays == null ? "dates missing" : workingDays.error();
            return new LeaveEligibility(balance.employee(), 0, balance.availableDays(),
                    false, false, "Cannot assess: " + detail);
        }

        int requested = workingDays.workingDays();
        int available = balance.availableDays();
        boolean eligible = requested <= available;
        String reason = eligible
                ? "Requested " + requested + " working day(s) within the available "
                + available + " day(s)."
                : "Requested " + requested + " working day(s) exceeds the available "
                + available + " day(s).";
        return new LeaveEligibility(balance.employee(), requested, available,
                eligible, true, reason);
    }
}
