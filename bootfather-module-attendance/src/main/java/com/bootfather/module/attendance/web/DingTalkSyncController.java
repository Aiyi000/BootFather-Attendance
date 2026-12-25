package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.domain.SyncRunEntity;
import com.bootfather.module.attendance.service.DingTalkAttendanceSyncService;
import com.bootfather.module.attendance.service.DingTalkClient;
import com.bootfather.module.attendance.service.DingTalkPeopleSyncService;
import com.bootfather.module.attendance.service.DingTalkSyncService;
import com.bootfather.module.attendance.service.PermissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * 钉钉同步接口（阶段 2d 平移原 /api/dingtalk/*）。
 *
 * <p>权限口径：状态/同步记录 attendance:dingtalk:read（超管+人事）；
 * 人员同步/打卡手动同步 attendance:dingtalk:sync（超管+人事，任务口径；
 * 原系统人员同步仅管理员，此处按 2d 任务放宽到人事）；
 * 请假状态同步/年假推送/全部透传 attendance:dingtalk:admin（仅超管，
 * 含原系统曾修过的班次详情透传缺管理员校验——此处全透传统一超管，不带洞过来）。
 * 服务层另有 requireAdmin/requireAdminOrHr 双层校验。</p>
 */
@Tag(name = "Plugin - Attendance DingTalk", description = "钉钉同步/透传")
@RestController
@RequestMapping("/api/v1/plugins/attendance/dingtalk")
@ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class DingTalkSyncController {

    private final DingTalkSyncService syncService;
    private final DingTalkAttendanceSyncService dailySyncService;
    private final DingTalkPeopleSyncService peopleSyncService;
    private final DingTalkClient client;
    private final PermissionService permission;

    public DingTalkSyncController(DingTalkSyncService syncService,
                                  DingTalkAttendanceSyncService dailySyncService,
                                  DingTalkPeopleSyncService peopleSyncService,
                                  DingTalkClient client, PermissionService permission) {
        this.syncService = syncService;
        this.dailySyncService = dailySyncService;
        this.peopleSyncService = peopleSyncService;
        this.client = client;
        this.permission = permission;
    }

    @Operation(summary = "钉钉同步模式状态")
    @SaCheckPermission("attendance:dingtalk:read")
    @GetMapping("/status")
    public ApiResponse<Map<String, Object>> status() {
        permission.requireAdminOrHr();
        return ApiResponse.ok(syncService.status());
    }

    @Operation(summary = "同步钉钉人员（考勤组成员→员工档案，不覆盖已有考勤组）")
    @SaCheckPermission("attendance:dingtalk:sync")
    @OperationLog(module = "ATTENDANCE_DINGTALK", action = "SYNC_PEOPLE", description = "同步钉钉人员")
    @PostMapping("/sync-people")
    public ApiResponse<Map<String, Object>> syncPeople(
            @RequestParam(value = "groupId", required = false) String groupId) {
        permission.requireAdminOrHr();
        return ApiResponse.ok(DingTalkPeopleSyncService.toMap(peopleSyncService.syncEmployees(groupId)));
    }

    @Operation(summary = "手动同步打卡记录（失败整单回滚，返回体 status 区分）")
    @SaCheckPermission("attendance:dingtalk:sync")
    @OperationLog(module = "ATTENDANCE_DINGTALK", action = "SYNC_ATTENDANCE", description = "手动同步钉钉打卡")
    @PostMapping("/sync-attendance")
    public ApiResponse<Map<String, Object>> syncAttendance(
            @RequestParam("start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam("end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(value = "dept", required = false) String dept) {
        permission.requireAdminOrHr();
        return ApiResponse.ok(dailySyncService.syncRange(start, end,
                dept == null || dept.isBlank() ? null : dept.trim(),
                "MANUAL", permission.me().userId(), permission.me().displayName()));
    }

    @Operation(summary = "同步记录列表（分页，最新在前）")
    @SaCheckPermission("attendance:dingtalk:read")
    @GetMapping("/sync-runs")
    public ApiResponse<Page<SyncRunEntity>> syncRuns(
            @RequestParam(value = "page", defaultValue = "1") long page,
            @RequestParam(value = "size", defaultValue = "10") long size) {
        permission.requireAdminOrHr();
        return ApiResponse.ok(dailySyncService.listRuns(page, size));
    }

    @Operation(summary = "同步请假状态（getleavestatus，仅超管）")
    @SaCheckPermission("attendance:dingtalk:admin")
    @OperationLog(module = "ATTENDANCE_DINGTALK", action = "SYNC_LEAVE", description = "同步钉钉请假状态")
    @PostMapping("/sync-leave-status")
    public ApiResponse<Map<String, Object>> syncLeaveStatus(
            @RequestParam("start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam("end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        permission.requireAdmin();
        return ApiResponse.ok(syncService.syncLeaveStatus(start, end));
    }

    @Operation(summary = "推送剩余年假到钉钉（仅超管）")
    @SaCheckPermission("attendance:dingtalk:admin")
    @OperationLog(module = "ATTENDANCE_DINGTALK", action = "PUSH_BALANCE", description = "推送年假余额到钉钉")
    @PostMapping("/holiday-balance/push")
    public ApiResponse<Map<String, Object>> pushAnnualBalance(
            @RequestParam(value = "year", required = false) Integer yearParam) {
        permission.requireAdmin();
        int year = yearParam != null ? yearParam : LocalDate.now().getYear();
        return ApiResponse.ok(syncService.pushAnnualBalanceToDingTalk(year));
    }

    @Operation(summary = "初始化钉钉假期额度（透传，仅超管）")
    @SaCheckPermission("attendance:dingtalk:admin")
    @OperationLog(module = "ATTENDANCE_DINGTALK", action = "INIT_QUOTA", description = "初始化钉钉假期额度")
    @PostMapping("/holiday-balance/init")
    public ApiResponse<JsonNode> initVacationQuota(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(syncService.initVacationQuota(body));
    }

    // ------------------------------------------------------------ 透传（全部仅超管）

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/schedules/listbyday")
    public ApiResponse<JsonNode> listScheduleByDay(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.listScheduleByDay(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/schedules/listbyusers")
    public ApiResponse<JsonNode> listScheduleByUsers(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.listScheduleByUsers(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/schedules/result/listbyids")
    public ApiResponse<JsonNode> listScheduleResultByIds(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.listScheduleResultByIds(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/schedules/listschedule")
    public ApiResponse<JsonNode> listSchedule(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.listSchedule(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/schedules/shift/listbydays")
    public ApiResponse<JsonNode> listScheduleSummaries(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.listScheduleSummaries(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/schedules/group/schedule/async")
    public ApiResponse<JsonNode> scheduleGroupAsync(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.scheduleGroupAsync(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @GetMapping("/shift/{shiftId}")
    public ApiResponse<JsonNode> getShiftDetail(@PathVariable("shiftId") long shiftId,
                                                @RequestParam("opUserId") String opUserId) {
        permission.requireAdmin();
        return ApiResponse.ok(client.getShiftDetail(client.legacyToken(), opUserId, shiftId));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/shifts/list")
    public ApiResponse<JsonNode> listShifts(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.listShifts(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/shifts/search")
    public ApiResponse<JsonNode> searchShift(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.searchShift(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/groups/simple")
    public ApiResponse<JsonNode> getSimpleGroups(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.getSimpleGroups(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/punch/list")
    public ApiResponse<JsonNode> getPunchResult(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.getPunchResult(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/punch/listrecord")
    public ApiResponse<JsonNode> getPunchDetails(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.getPunchDetails(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/report/isopensmartreport")
    public ApiResponse<JsonNode> isOpenSmartReport(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.isOpenSmartReport(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/report/getattcolumns")
    public ApiResponse<JsonNode> getAttColumns(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.getAttColumns(client.legacyToken(), body));
    }

    @SaCheckPermission("attendance:dingtalk:admin")
    @PostMapping("/report/getcolumnval")
    public ApiResponse<JsonNode> getColumnVal(@RequestBody Map<String, Object> body) {
        permission.requireAdmin();
        return ApiResponse.ok(client.getColumnVal(client.legacyToken(), body));
    }
}
