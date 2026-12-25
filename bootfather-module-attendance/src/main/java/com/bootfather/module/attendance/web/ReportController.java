package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.module.attendance.model.MonthlyReportView;
import com.bootfather.module.attendance.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 月度报表 REST 控制器（逻辑对齐原考勤系统 ReportController）。
 *
 * <p>权限：attendance:report:read 授超级管理员/人事/部门负责人，
 * 普通员工无此权限码直接 403（服务层再拦一层）；负责人只看本部门及下级。</p>
 */
@Tag(name = "Plugin - Attendance Report", description = "月度报表")
@RestController
@RequestMapping("/api/v1/plugins/attendance/reports")
@ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ReportController {

    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @Operation(summary = "部门月度汇总")
    @SaCheckPermission("attendance:report:read")
    @GetMapping("/monthly")
    public ApiResponse<List<MonthlyReportView.DeptRow>> monthly(
            @RequestParam("year") int year, @RequestParam("month") int month) {
        return ApiResponse.ok(service.monthlyReport(year, month));
    }

    @Operation(summary = "员工月度工时")
    @SaCheckPermission("attendance:report:read")
    @GetMapping("/monthly/employee-hours")
    public ApiResponse<List<MonthlyReportView.EmployeeHoursRow>> employeeHours(
            @RequestParam("year") int year, @RequestParam("month") int month) {
        return ApiResponse.ok(service.employeeMonthlyHours(year, month));
    }

    @Operation(summary = "月度报表逐日明细")
    @SaCheckPermission("attendance:report:read")
    @GetMapping("/monthly-detail")
    public ApiResponse<MonthlyReportView.Detail> monthlyDetail(
            @RequestParam(value = "groupId", required = false) Long groupId,
            @RequestParam(value = "deptId", required = false) Long deptId,
            @RequestParam("year") int year,
            @RequestParam("month") int month,
            @RequestParam(value = "onlyAbnormal", required = false, defaultValue = "false")
            boolean onlyAbnormal) {
        return ApiResponse.ok(service.monthlyDetail(groupId, deptId, year, month, onlyAbnormal));
    }
}
