package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.model.DailyCheckView;
import com.bootfather.module.attendance.model.PunchCommand;
import com.bootfather.module.attendance.model.PunchView;
import com.bootfather.module.attendance.service.DailyCheckService;
import com.bootfather.module.attendance.service.PunchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 每日核对与打卡录入 REST 控制器（逻辑对齐原考勤系统 CheckController）。
 *
 * <p>权限：核对读/手动核对全角色（范围过滤：负责人本部门及下级、员工仅自己）；
 * 打卡录入 attendance:punch:write 仅超级管理员+人事（钉钉同步阶段 2d 前的数据入口）。
 * 每天凌晨 1 点自动核对前一天见 DailyCheckJob。</p>
 */
@Tag(name = "Plugin - Attendance Daily Check", description = "每日核对/打卡录入")
@RestController
@RequestMapping("/api/v1/plugins/attendance/check")
@ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DailyCheckController {

    private final DailyCheckService checkService;
    private final PunchService punchService;

    public DailyCheckController(DailyCheckService checkService, PunchService punchService) {
        this.checkService = checkService;
        this.punchService = punchService;
    }

    @Operation(summary = "当日核对结果")
    @SaCheckPermission("attendance:check:read")
    @GetMapping
    public ApiResponse<List<DailyCheckView>> list(
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(checkService.list(date));
    }

    @Operation(summary = "手动触发当日核对")
    @SaCheckPermission("attendance:check:run")
    @OperationLog(module = "ATTENDANCE_CHECK", action = "RUN_DAILY_CHECK", description = "手动每日核对")
    @PostMapping("/run")
    public ApiResponse<List<DailyCheckView>> run(
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(checkService.runForCurrentUser(date));
    }

    @Operation(summary = "当日打卡记录")
    @SaCheckPermission("attendance:check:read")
    @GetMapping("/punches")
    public ApiResponse<List<PunchView>> punches(
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(punchService.list(date));
    }

    @Operation(summary = "手动录入打卡")
    @SaCheckPermission("attendance:punch:write")
    @OperationLog(module = "ATTENDANCE_CHECK", action = "SAVE_PUNCH", description = "手动录入打卡")
    @PostMapping("/punches")
    public ApiResponse<PunchView> savePunch(@Valid @RequestBody PunchCommand cmd) {
        return ApiResponse.ok(punchService.save(cmd));
    }
}
