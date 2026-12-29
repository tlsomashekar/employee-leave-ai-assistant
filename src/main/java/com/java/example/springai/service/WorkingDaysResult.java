package com.java.example.springai.service;

/**
 * Typed result of a working-day calculation. Replaces the prose strings the
 * calculator used to return so callers (tools, eligibility) never parse text.
 */
public record WorkingDaysResult(int workingDays, String error) {

    public static WorkingDaysResult of(int days) {
        return new WorkingDaysResult(days, null);
    }

    public static WorkingDaysResult invalid(String message) {
        return new WorkingDaysResult(-1, message);
    }

    public boolean valid() {
        return error == null;
    }
}
