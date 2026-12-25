package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.service.ForbiddenException;

import com.bootfather.module.attendance.domain.Notification;
import com.bootfather.module.attendance.service.NotificationService;
import com.bootfather.module.attendance.service.PermissionService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 站内通知接口（/api/notifications）：当前登录用户自己的通知。
 * 通知只写库，不接任何外部消息通道。钉钉考勤同步失败时给管理员与人事发
 * SYSTEM 类型通知，前端右上角铃铛展示未读数与列表。
 */
@RestController
@RequestMapping("/api/v1/plugins/attendance/notifications")
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class NotificationController {
    private final NotificationService notificationService;
    private final PermissionService permission;

    NotificationController(NotificationService n, PermissionService p) {
        this.notificationService = n; this.permission = p;
    }

    /** 我的通知列表（最新在前，默认 20 条，最多 200 条）。 */
    @SaCheckPermission("attendance:notification:read")
    @GetMapping
    public ApiResponse<List<Notification>> list(@RequestParam(value = "limit", defaultValue = "20") int limit) {
        return ApiResponse.ok(notificationService.listForUser(permission.me().userId(), limit));
    }

    /** 我的未读通知数（前端铃铛角标用）。 */
    @SaCheckPermission("attendance:notification:read")
    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Object>> unreadCount() {
        return ApiResponse.ok(Map.of("unreadCount", notificationService.unreadCount(permission.me().userId())));
    }

    /** 标记一条为已读（只能标自己的）。 */
    @SaCheckPermission("attendance:notification:read")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/read")
    public ApiResponse<Map<String, Object>> markRead(@PathVariable("id") Long id) {
        notificationService.markRead(id, permission.me().userId());
        return ApiResponse.ok(Map.of("ok", true));
    }

    /** 全部标为已读。 */
    @SaCheckPermission("attendance:notification:read")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/read-all")
    public ApiResponse<Map<String, Object>> markAllRead() {
        notificationService.markAllRead(permission.me().userId());
        return ApiResponse.ok(Map.of("ok", true));
    }
}
