package com.java.example.springai.service;

/**
 * Typed, deterministic assessment. Computed in Java from typed inputs; the
 * model may only explain it, never change it.
 */
public record LeaveEligibility(
        String employee,
        int requestedWorkingDays,
        int availableDays,
        boolean eligible,
        boolean managerApprovalRequired,
        String reason) {
}
