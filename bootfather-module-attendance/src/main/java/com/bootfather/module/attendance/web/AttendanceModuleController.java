package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 考勤插件模块信息接口（骨架健康检查：确认模块已装配、开关生效）。
 */
@Tag(name = "Plugin - Attendance", description = "考勤插件模块信息")
@RestController
@RequestMapping("/api/v1/plugins/attendance")
@ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class AttendanceModuleController {

    @Operation(summary = "考勤插件模块信息")
    @SaCheckPermission("attendance:calendar:read")
    @GetMapping("/info")
    public ApiResponse<Map<String, Object>> info() {
        return ApiResponse.ok(Map.of(
                "module", "bootfather-module-attendance",
                "enabled", true,
                "stage", "stage-1 work-calendar",
                "workflowEngine", "WarmFlow 1.8.9 (sb4 starter)"));
    }
}
