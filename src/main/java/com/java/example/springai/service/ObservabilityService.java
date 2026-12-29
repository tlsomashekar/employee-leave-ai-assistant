package com.java.example.springai.service;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Structured, greppable observability for the AI path.
 *
 * Two loggers with one JSON object per line:
 * - ai.tools  — every tool call: name, arguments, typed result, latency.
 * - ai.model  — every model-touching endpoint: endpoint, latency, error.
 *
 * Privacy rules: user message text is NEVER logged here (only endpoint
 * names and latencies); tool arguments are synthetic fixture data
 * (employee names, dates). Secrets never enter this class.
 */
@Service
public class ObservabilityService {

    private static final Logger TOOL_LOG = LoggerFactory.getLogger("ai.tools");
    private static final Logger MODEL_LOG = LoggerFactory.getLogger("ai.model");

    /** Builds the tool-call log line. Public and side-effect-free for testing. */
    public String formatToolCall(String tool, Map<String, String> args, Object result, long latencyMs) {
        StringBuilder json = new StringBuilder("{\"event\":\"tool_call\",\"tool\":\"");
        json.append(tool).append("\",\"latencyMs\":").append(latencyMs).append(",\"args\":{");
        boolean first = true;
        for (Map.Entry<String, String> entry : args.entrySet()) {
            if (!first) {
                json.append(',');
            }
            json.append(quote(entry.getKey())).append(':').append(quote(nullSafe(entry.getValue())));
            first = false;
        }
        json.append("},\"result\":").append(quote(String.valueOf(result))).append('}');
        return json.toString();
    }

    /** Builds the model-call log line. Tokens are optional (provider-dependent). */
    public String formatModelCall(String endpoint, long latencyMs, String error) {
        return "{\"event\":\"model_call\",\"endpoint\":" + quote(endpoint)
                + ",\"latencyMs\":" + latencyMs
                + ",\"error\":" + quote(error == null ? "" : error) + "}";
    }

    public void logToolCall(String tool, Map<String, String> args, Object result, long latencyMs) {
        TOOL_LOG.info(formatToolCall(tool, args, result, latencyMs));
    }

    public void logModelCall(String endpoint, long latencyMs, String error) {
        MODEL_LOG.info(formatModelCall(endpoint, latencyMs, error));
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
