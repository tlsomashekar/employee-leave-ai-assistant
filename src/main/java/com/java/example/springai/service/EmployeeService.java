package com.java.example.springai.service;

import org.springframework.stereotype.Service;

@Service
public class EmployeeService {

    /**
     * Typed lookup. The employee name (whether typed by a user or extracted
     * by a model) is inert data used only to select a fixture row — it can
     * never authorize anything or change a computed result.
     */
    public BalanceResult getEmployeeLeaveBalance(String employee) {
        String key = employee == null ? "" : employee.trim().toLowerCase();
        return switch (key) {
            case "john" -> BalanceResult.of("John", 12);
            case "mary" -> BalanceResult.of("Mary", 8);
            case "alex" -> BalanceResult.of("Alex", 15);
            default -> BalanceResult.notFound(employee == null ? "" : employee.trim());
        };
    }
}
