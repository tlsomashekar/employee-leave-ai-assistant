package com.java.example.springai.controller;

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
import com.java.example.springai.service.WorkingDaysResult;

@RestController
public class ChatController {

    private final ChatClient chatClient;
    private final EmployeeService employeeService;
    private final LeavePolicyService leavePolicyService;
    private final DateCalculationService dateCalculationService;
    private final LeaveEligibilityService leaveEligibilityService;

    public ChatController(ChatClient.Builder chatClientBuilder,
                          EmployeeService employeeService,
                          LeavePolicyService leavePolicyService,
                          DateCalculationService dateCalculationService,
                          LeaveEligibilityService leaveEligibilityService) {
        this.chatClient = chatClientBuilder.build();
        this.employeeService = employeeService;
        this.leavePolicyService = leavePolicyService;
        this.dateCalculationService = dateCalculationService;
        this.leaveEligibilityService = leaveEligibilityService;
    }

    @GetMapping("/ai")
    public String askAI(
            @RequestParam String message) {

        return chatClient
                .prompt()
                .user(message)
                .call()
                .content();
    }

    @GetMapping("/leave")
    public LeaveRequest createLeaveRequest(@RequestParam String message) {

        return chatClient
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
    }

    @Tool(description = "Get the remaining annual leave balance for an employee as structured data")
    public BalanceResult getLeaveBalance(String employee) {
        return employeeService.getEmployeeLeaveBalance(employee);
    }

    @GetMapping("/leave-balance")
    public String leaveBalance(@RequestParam String message) {

        return chatClient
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
    }

    @Tool(description = "Get the annual leave policy and eligibility rules")
    public String getLeavePolicy() {
        return leavePolicyService.getLeavePolicy();
    }

    @Tool(description = "Calculate the number of working days between two dates as structured data. Dates must use yyyy-MM-dd format.")
    public WorkingDaysResult countWorkingDays(String startDate, String endDate) {
        return dateCalculationService.countWorkingDays(startDate, endDate);
    }

    /**
     * Deterministic assessment tool: the model supplies the request facts,
     * Java computes the decision from typed lookups. Model wording can never
     * alter the returned eligibility.
     */
    @Tool(description = "Assess leave eligibility for an employee between two dates using deterministic Java rules. Dates must use yyyy-MM-dd format.")
    public LeaveEligibility assessEligibility(String employee, String startDate, String endDate) {
        BalanceResult balance = employeeService.getEmployeeLeaveBalance(employee);
        WorkingDaysResult workingDays = dateCalculationService.countWorkingDays(startDate, endDate);
        return leaveEligibilityService.assess(balance, workingDays);
    }

    @PostMapping("/leave-assessment")
    public String assessLeave(@RequestBody LeaveAssessmentRequest request) {

        return chatClient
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
    }
}
