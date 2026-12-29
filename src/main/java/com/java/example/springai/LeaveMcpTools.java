package com.java.example.springai;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import com.java.example.springai.service.BalanceResult;
import com.java.example.springai.service.DateCalculationService;
import com.java.example.springai.service.EmployeeService;
import com.java.example.springai.service.LeavePolicyService;
import com.java.example.springai.service.WorkingDaysResult;

/**
 * MCP-facing adapter over the shared domain services. The duplicated balance
 * switch is gone: local tools and MCP tools now delegate to the same beans,
 * so results cannot drift between the two paths.
 */
@Component
public class LeaveMcpTools {

    private final EmployeeService employeeService;
    private final LeavePolicyService leavePolicyService;
    private final DateCalculationService dateCalculationService;

    public LeaveMcpTools(EmployeeService employeeService,
                         LeavePolicyService leavePolicyService,
                         DateCalculationService dateCalculationService) {
        this.employeeService = employeeService;
        this.leavePolicyService = leavePolicyService;
        this.dateCalculationService = dateCalculationService;
    }

    @McpTool(
            name = "get_leave_balance",
            description = "Get the remaining annual leave balance for an employee as structured data"
    )
    public BalanceResult getLeaveBalance(
            @McpToolParam(
                    description = "Employee name, for example John or Mary",
                    required = true
            )
            String employeeName
    ) {
        return employeeService.getEmployeeLeaveBalance(employeeName);
    }

    @McpTool(
            name = "get_leave_policy",
            description = "Get the annual leave policy and eligibility rules"
    )
    public String getLeavePolicy() {
        return leavePolicyService.getLeavePolicy();
    }

    @McpTool(
            name = "count_working_days",
            description = "Calculate the number of working days between two dates as structured data. Dates must use yyyy-MM-dd format."
    )
    public WorkingDaysResult countWorkingDays(
            @McpToolParam(description = "Start date in yyyy-MM-dd format", required = true)
            String startDate,
            @McpToolParam(description = "End date in yyyy-MM-dd format", required = true)
            String endDate
    ) {
        return dateCalculationService.countWorkingDays(startDate, endDate);
    }
}
