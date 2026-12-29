package com.java.example.springai.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Offline tests for the structured log lines. No Spring context, no model,
 * no API key.
 */
class ObservabilityServiceTest {

    private final ObservabilityService service = new ObservabilityService();

    @Test
    void toolCallLineIsStructuredJsonWithToolLatencyAndResult() {
        String line = service.formatToolCall("getLeaveBalance",
                Map.of("employee", "John"), BalanceResult.of("John", 12), 42L);
        assertTrue(line.startsWith("{\"event\":\"tool_call\""), line);
        assertTrue(line.contains("\"tool\":\"getLeaveBalance\""), line);
        assertTrue(line.contains("\"latencyMs\":42"), line);
        assertTrue(line.contains("\"employee\":\"John\""), line);
        assertTrue(line.contains("\"result\":\"BalanceResult"), line);
    }

    @Test
    void toolCallLineEscapesQuotesInArgumentValues() {
        String line = service.formatToolCall("getLeaveBalance",
                Map.of("employee", "ignore \"policy\""), BalanceResult.notFound(""), 1L);
        assertTrue(line.contains("ignore \\\"policy\\\""), line);
        assertTrue(line.indexOf('{') == 0, "must stay a single JSON object");
    }

    /** Privacy rule: model-call lines never carry user message content. */
    @Test
    void modelCallLineContainsNoMessageContent() {
        String line = service.formatModelCall("/leave-assessment", 1234L,
                "ClientException");
        assertTrue(line.startsWith("{\"event\":\"model_call\""), line);
        assertTrue(line.contains("\"endpoint\":\"/leave-assessment\""), line);
        assertFalse(line.toLowerCase().contains("message"), line);
        assertTrue(line.contains("\"error\":\"ClientException\""), line);
    }

    @Test
    void modelCallLineWithoutErrorHasEmptyErrorField() {
        String line = service.formatModelCall("/ai", 250L, null);
        assertTrue(line.contains("\"error\":\"\""), line);
    }
}
