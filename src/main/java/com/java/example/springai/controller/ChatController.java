package com.java.example.springai.controller;

import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.java.example.springai.model.LeaveAssessmentRequest;
import com.java.example.springai.model.LeaveRequest;
import com.java.example.springai.service.BalanceResult;
import com.java.example.springai.service.DateCalculationService;
import com.java.example.springai.service.EmployeeService;
import com.java.example.springai.service.LeaveEligibility;
import com.java.example.springai.service.LeaveEligibilityService;
import com.java.example.springai.service.LeavePolicyService;
import com.java.example.springai.service.ObservabilityService;
import com.java.example.springai.service.WorkingDaysResult;

@RestController
public class ChatController {

    private final ChatClient chatClient;
    private final EmployeeService employeeService;
    private final LeavePolicyService leavePolicyService;
    private final DateCalculationService dateCalculationService;
    private final LeaveEligibilityService leaveEligibilityService;
    private final ObservabilityService observability;

    public ChatController(ChatClient.Builder chatClientBuilder,
                          EmployeeService employeeService,
                          LeavePolicyService leavePolicyService,
                          DateCalculationService dateCalculationService,
                          LeaveEligibilityService leaveEligibilityService,
                          ObservabilityService observability) {
        this.chatClient = chatClientBuilder.build();
        this.employeeService = employeeService;
        this.leavePolicyService = leavePolicyService;
        this.dateCalculationService = dateCalculationService;
        this.leaveEligibilityService = leaveEligibilityService;
        this.observability = observability;
    }

    @GetMapping("/ai")
    public String askAI(@RequestParam String message) {
        long start = System.currentTimeMillis();
        try {
            String content = chatClient.prompt().user(message).call().content();
            observability.logModelCall("/ai", System.currentTimeMillis() - start, null);
            return content;
        } catch (RuntimeException e) {
            observability.logModelCall("/ai", System.currentTimeMillis() - start,
                    e.getClass().getSimpleName());
            throw e;
        }
    }

    @GetMapping("/leave")
    public LeaveRequest createLeaveRequest(@RequestParam String message) {
        long start = System.currentTimeMillis();
        try {
            LeaveRequest result = chatClient
                    .prompt()
                    .system("""
                            Extract leave request information from the user's message.

                            Rules:
                            - Return only information that can be reasonably inferred.
                            - If employee is not mentioned, use "unknown".
                            - If leave type is not mentioned, infer it only when obvious.
                            - Use ISO date format: yyyy-MM-dd.
                            - Do not invent dates or information.
                            """)
                    .user(message)
                    .call()
                    .entity(LeaveRequest.class);
            observability.logModelCall("/leave", System.currentTimeMillis() - start, null);
            return result;
        } catch (RuntimeException e) {
            observability.logModelCall("/leave", System.currentTimeMillis() - start,
                    e.getClass().getSimpleName());
            throw e;
        }
    }

    @Tool(description = "Get the remaining annual leave balance for an employee as structured data")
    public BalanceResult getLeaveBalance(String employee) {
        long start = System.currentTimeMillis();
        BalanceResult result = employeeService.getEmployeeLeaveBalance(employee);
        observability.logToolCall("getLeaveBalance",
                Map.of("employee", safe(employee)), result, System.currentTimeMillis() - start);
        return result;
    }

    @GetMapping("/leave-balance")
    public String leaveBalance(@RequestParam String message) {
        long start = System.currentTimeMillis();
        try {
            String content = chatClient
                    .prompt()
                    .system("""
                            You are an HR assistant.

                            Help employees understand their leave balance.

                            If the user asks about a specific employee's
                            leave balance, use the getLeaveBalance tool.

                            Do not invent leave balances.
                            """)
                    .user(message)
                    .tools(this)
                    .call()
                    .content();
            observability.logModelCall("/leave-balance", System.currentTimeMillis() - start, null);
            return content;
        } catch (RuntimeException e) {
            observability.logModelCall("/leave-balance", System.currentTimeMillis() - start,
                    e.getClass().getSimpleName());
            throw e;
        }
    }

    @Tool(description = "Get the annual leave policy and eligibility rules")
    public String getLeavePolicy() {
        long start = System.currentTimeMillis();
        String result = leavePolicyService.getLeavePolicy();
        observability.logToolCall("getLeavePolicy", Map.of(), result, System.currentTimeMillis() - start);
        return result;
    }

    @Tool(description = "Calculate the number of working days between two dates as structured data. Dates must use yyyy-MM-dd format.")
    public WorkingDaysResult countWorkingDays(String startDate, String endDate) {
        long start = System.currentTimeMillis();
        WorkingDaysResult result = dateCalculationService.countWorkingDays(startDate, endDate);
        observability.logToolCall("countWorkingDays",
                Map.of("startDate", safe(startDate), "endDate", safe(endDate)),
                result, System.currentTimeMillis() - start);
        return result;
    }

    /**
     * Deterministic assessment tool: the model supplies the request facts,
     * Java computes the decision from typed lookups. Model wording can never
     * alter the returned eligibility.
     */
    @Tool(description = "Assess leave eligibility for an employee between two dates using deterministic Java rules. Dates must use yyyy-MM-dd format.")
    public LeaveEligibility assessEligibility(String employee, String startDate, String endDate) {
        long start = System.currentTimeMillis();
        BalanceResult balance = employeeService.getEmployeeLeaveBalance(employee);
        WorkingDaysResult workingDays = dateCalculationService.countWorkingDays(startDate, endDate);
        LeaveEligibility result = leaveEligibilityService.assess(balance, workingDays);
        observability.logToolCall("assessEligibility",
                Map.of("employee", safe(employee), "startDate", safe(startDate), "endDate", safe(endDate)),
                result, System.currentTimeMillis() - start);
        return result;
    }

    @PostMapping("/leave-assessment")
    public String assessLeave(@RequestBody LeaveAssessmentRequest request) {
        long start = System.currentTimeMillis();
        try {
            String content = chatClient
                    .prompt()
                    .system("""
                            You are an HR leave assessment assistant.

                            You have access to these tools:
                            1. getLeaveBalance: retrieves an employee's available leave as structured data.
                            2. getLeavePolicy: retrieves company leave rules.
                            3. countWorkingDays: calculates working days between dates as structured data.
                            4. assessEligibility: computes the eligibility decision with deterministic Java rules.

                            Instructions:
                            - Always use the assessEligibility tool for the decision.
                            - The tool result is authoritative: explain it in plain language.
                            - Do not recompute, override, or reinterpret the decision.
                            - Do not invent employee balances or policy details.
                            - Do not claim leave has been approved or booked.
                            - Mention that manager approval is still required.
                            - If information is missing, ask for clarification.
                            """)
                    .user(request.message())
                    .tools(this)
                    .call()
                    .content();
            observability.logModelCall("/leave-assessment", System.currentTimeMillis() - start, null);
            return content;
        } catch (RuntimeException e) {
            observability.logModelCall("/leave-assessment", System.currentTimeMillis() - start,
                    e.getClass().getSimpleName());
            throw e;
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
