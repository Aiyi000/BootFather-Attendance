package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.model.DepartmentOptionView;
import com.bootfather.module.attendance.model.EmployeeView;
import com.bootfather.module.attendance.model.SaveEmployeeCommand;
import com.bootfather.module.attendance.service.EmployeeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 员工扩展档案 REST 控制器（部门/账号主数据在平台 IAM，这里只维护考勤扩展字段）。
 *
 * <p>权限：读 attendance:employee:read 全角色（行级范围服务层过滤：部门负责人看本部门及下级、
 * 普通员工只看自己）；增改 attendance:employee:write（超级管理员+人事）。
 * 钉钉人员同步阶段 2d 再接。</p>
 */
@Tag(name = "Plugin - Attendance Employee", description = "员工扩展档案（关联 IAM 账号/部门）")
@RestController
@RequestMapping("/api/v1/plugins/attendance/employees")
@ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class EmployeeController {

    private final EmployeeService service;

    public EmployeeController(EmployeeService service) {
        this.service = service;
    }

    @Operation(summary = "人员列表（按数据范围过滤）")
    @SaCheckPermission("attendance:employee:read")
    @GetMapping
    public ApiResponse<List<EmployeeView>> list() {
        return ApiResponse.ok(service.list());
    }

    @Operation(summary = "部门下拉（读 IAM 部门树，按数据范围过滤）")
    @SaCheckPermission("attendance:employee:read")
    @GetMapping("/departments")
    public ApiResponse<List<DepartmentOptionView>> departments() {
        return ApiResponse.ok(service.departments());
    }

    @Operation(summary = "员工详情")
    @SaCheckPermission("attendance:employee:read")
    @GetMapping("/{id}")
    public ApiResponse<EmployeeView> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @Operation(summary = "新建员工档案")
    @SaCheckPermission("attendance:employee:write")
    @OperationLog(module = "ATTENDANCE_EMPLOYEE", action = "CREATE_EMPLOYEE", description = "新建员工档案")
    @PostMapping
    public ApiResponse<EmployeeView> create(@Valid @RequestBody SaveEmployeeCommand cmd) {
        return ApiResponse.ok(service.save(new SaveEmployeeCommand(null, cmd.iamUserId(), cmd.name(),
                cmd.deptId(), cmd.dingtalkUserid(), cmd.dingtalkUnionid(), cmd.mobile(), cmd.hireDate(),
                cmd.groupId(), cmd.sortOrder(), cmd.status())));
    }

    @Operation(summary = "编辑员工档案")
    @SaCheckPermission("attendance:employee:write")
    @OperationLog(module = "ATTENDANCE_EMPLOYEE", action = "UPDATE_EMPLOYEE", description = "编辑员工档案")
    @PutMapping("/{id}")
    public ApiResponse<EmployeeView> update(@PathVariable Long id,
                                            @Valid @RequestBody SaveEmployeeCommand cmd) {
        return ApiResponse.ok(service.save(new SaveEmployeeCommand(id, cmd.iamUserId(), cmd.name(),
                cmd.deptId(), cmd.dingtalkUserid(), cmd.dingtalkUnionid(), cmd.mobile(), cmd.hireDate(),
                cmd.groupId(), cmd.sortOrder(), cmd.status())));
    }
}
