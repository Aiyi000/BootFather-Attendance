package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.model.BatchScheduleCommand;
import com.bootfather.module.attendance.model.MonthGridView;
import com.bootfather.module.attendance.model.ReorderEmployeesCommand;
import com.bootfather.module.attendance.model.SaveMonthGridCommand;
import com.bootfather.module.attendance.model.SaveMonthGridResult;
import com.bootfather.module.attendance.model.ScheduleView;
import com.bootfather.module.attendance.service.ScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 排班 REST 控制器（月网格/批量/行顺序，逻辑对齐原考勤系统）。
 *
 * <p>权限：读 attendance:schedule:read 全角色（负责人只看本部门及下级、员工只看自己一行）；
 * 写 attendance:schedule:write 仅超级管理员+部门负责人，人事不可改排班
 * （兼任负责人时服务层再按角色拦截）。</p>
 */
@Tag(name = "Plugin - Attendance Schedule", description = "月度排班/批量排班/行顺序")
@RestController
@RequestMapping("/api/v1/plugins/attendance/schedules")
@ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ScheduleController {

    private final ScheduleService service;

    public ScheduleController(ScheduleService service) {
        this.service = service;
    }

    @Operation(summary = "排班列表")
    @SaCheckPermission("attendance:schedule:read")
    @GetMapping
    public ApiResponse<List<ScheduleView>> list(
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(value = "employeeId", required = false) Long employeeId) {
        return ApiResponse.ok(service.list(date, employeeId));
    }

    @Operation(summary = "月度排班表")
    @SaCheckPermission("attendance:schedule:read")
    @GetMapping("/grid")
    public ApiResponse<MonthGridView> grid(
            @RequestParam(value = "groupId", required = false) Long groupId,
            @RequestParam("year") int year,
            @RequestParam("month") int month) {
        return ApiResponse.ok(service.monthGrid(groupId, year, month));
    }

    @Operation(summary = "保存月度排班表（整月原子）")
    @SaCheckPermission("attendance:schedule:write")
    @OperationLog(module = "ATTENDANCE_SCHEDULE", action = "SAVE_MONTH_GRID", description = "保存月度排班")
    @PostMapping("/grid")
    public ApiResponse<SaveMonthGridResult> saveGrid(@Valid @RequestBody SaveMonthGridCommand cmd) {
        return ApiResponse.ok(service.saveMonthGrid(cmd));
    }

    @Operation(summary = "批量排班（可跳过休息日）")
    @SaCheckPermission("attendance:schedule:write")
    @OperationLog(module = "ATTENDANCE_SCHEDULE", action = "BATCH_SCHEDULE", description = "批量排班")
    @PostMapping("/batch")
    public ApiResponse<List<ScheduleView>> batch(@Valid @RequestBody BatchScheduleCommand cmd) {
        return ApiResponse.ok(service.batch(cmd));
    }

    @Operation(summary = "调整部门员工行顺序")
    @SaCheckPermission("attendance:schedule:write")
    @OperationLog(module = "ATTENDANCE_SCHEDULE", action = "REORDER_EMPLOYEES", description = "调整员工行顺序")
    @PutMapping("/order")
    public ApiResponse<Void> reorder(@Valid @RequestBody ReorderEmployeesCommand cmd) {
        service.reorder(cmd);
        return ApiResponse.ok();
    }
}
