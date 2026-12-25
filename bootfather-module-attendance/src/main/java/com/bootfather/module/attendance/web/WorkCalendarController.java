package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.model.SaveWorkCalendarDayCommand;
import com.bootfather.module.attendance.model.WorkCalendarDayView;
import com.bootfather.module.attendance.service.WorkCalendarService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 节假日历 REST 控制器：例外日期（放假日/调休上班日/公司自定假）的查询与维护。
 *
 * <p>权限映射（对齐原考勤系统口径）：查询 attendance:calendar:read 全角色可读
 * （排班/月报标注、加班子类型展示都要用）；新建/编辑 attendance:calendar:write
 * （超级管理员 + 人事 HR）；删除 attendance:calendar:delete 仅超级管理员。
 * 写操作经平台 {@code @OperationLog} 审计落 bf_iam_audit_log。</p>
 */
@Tag(name = "Plugin - Attendance Work Calendar", description = "节假日历（放假日/调休上班日/公司自定假）")
@RestController
@RequestMapping("/api/v1/plugins/attendance/work-calendar")
@ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class WorkCalendarController {

    private final WorkCalendarService service;

    public WorkCalendarController(WorkCalendarService service) {
        this.service = service;
    }

    @Operation(summary = "查询某月例外日期（key 为日期字符串）")
    @SaCheckPermission("attendance:calendar:read")
    @GetMapping
    public ApiResponse<Map<String, WorkCalendarDayView>> month(@RequestParam("year") int year,
                                                               @RequestParam("month") int month) {
        return ApiResponse.ok(service.monthExceptions(year, month));
    }

    @Operation(summary = "查询某年全部例外日期（管理页列表）")
    @SaCheckPermission("attendance:calendar:read")
    @GetMapping("/year")
    public ApiResponse<List<WorkCalendarDayView>> year(@RequestParam("year") int year) {
        return ApiResponse.ok(service.yearExceptions(year));
    }

    @Operation(summary = "新建日历记录")
    @SaCheckPermission("attendance:calendar:write")
    @OperationLog(module = "ATTENDANCE_CALENDAR", action = "CREATE_CALENDAR_DAY", description = "新建节假日历记录")
    @PostMapping
    public ApiResponse<WorkCalendarDayView> create(@Valid @RequestBody SaveWorkCalendarDayCommand cmd) {
        return ApiResponse.ok(service.save(new SaveWorkCalendarDayCommand(
                null, cmd.calDate(), cmd.dayType(), cmd.name(), cmd.statutory())));
    }

    @Operation(summary = "编辑日历记录")
    @SaCheckPermission("attendance:calendar:write")
    @OperationLog(module = "ATTENDANCE_CALENDAR", action = "UPDATE_CALENDAR_DAY", description = "编辑节假日历记录")
    @PutMapping("/{id}")
    public ApiResponse<WorkCalendarDayView> update(@PathVariable Long id,
                                                   @Valid @RequestBody SaveWorkCalendarDayCommand cmd) {
        return ApiResponse.ok(service.save(new SaveWorkCalendarDayCommand(
                id, cmd.calDate(), cmd.dayType(), cmd.name(), cmd.statutory())));
    }

    @Operation(summary = "删除日历记录")
    @SaCheckPermission("attendance:calendar:delete")
    @OperationLog(module = "ATTENDANCE_CALENDAR", action = "DELETE_CALENDAR_DAY", description = "删除节假日历记录")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ApiResponse.ok();
    }
}
