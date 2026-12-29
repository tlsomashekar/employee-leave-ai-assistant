package com.java.example.springai.service;

/**
 * Typed result of a balance lookup. The fixture switch stays, but callers
 * receive numbers and a found flag instead of a sentence to parse.
 */
public record BalanceResult(String employee, int availableDays, boolean found) {

    public static BalanceResult of(String employee, int availableDays) {
        return new BalanceResult(employee, availableDays, true);
    }

    public static BalanceResult notFound(String employee) {
        return new BalanceResult(employee, -1, false);
    }
}
