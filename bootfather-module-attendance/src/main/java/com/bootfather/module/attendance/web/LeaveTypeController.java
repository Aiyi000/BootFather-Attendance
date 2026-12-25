package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.service.ForbiddenException;

import com.bootfather.module.attendance.service.AttendanceBusinessException;

import com.bootfather.module.attendance.mapper.LeaveMapper;
import com.bootfather.module.attendance.mapper.LeaveTypeMapper;
import com.bootfather.module.attendance.domain.LeaveRecord;
import com.bootfather.module.attendance.domain.LeaveType;
import com.bootfather.module.attendance.service.LeaveTypeService;
import com.bootfather.module.attendance.service.PermissionService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/** 假期类型管理：列表公开给登录用户（申请下拉用）；新建/编辑仅 ADMIN/HR；删除仅 ADMIN。 */
@RestController
@RequestMapping("/api/v1/plugins/attendance/leave-types")
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class LeaveTypeController {
    private final LeaveTypeMapper mapper;
    private final LeaveMapper leaveMapper;
    private final LeaveTypeService service;
    private final PermissionService permission;

    LeaveTypeController(LeaveTypeMapper mapper, LeaveMapper leaveMapper,
                        LeaveTypeService service, PermissionService permission) {
        this.mapper = mapper; this.leaveMapper = leaveMapper;
        this.service = service; this.permission = permission;
    }

    /** 假期类型列表：?enabled=true 时只返回启用中的（申请下拉用）。 */
    @SaCheckPermission("attendance:leave-type:read")
    @GetMapping
    public ApiResponse<List<LeaveType>> list(@RequestParam(value = "enabled", required = false) Boolean enabled) {
        return ApiResponse.ok(Boolean.TRUE.equals(enabled) ? service.listEnabled() : service.listAll());
    }

    @SaCheckPermission("attendance:leave-type:read")
    @GetMapping("/{id}")
    public ApiResponse<LeaveType> get(@PathVariable("id") Long id) {
        LeaveType t = mapper.selectById(id);
        if (t == null) throw new AttendanceBusinessException("假期类型不存在：id=" + id);
        return ApiResponse.ok(t);
    }

    @SaCheckPermission("attendance:leave-type:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping
        public ApiResponse<LeaveType> create(@RequestBody LeaveType input) {
        permission.requireAdminOrHr();
        if (input.getCode() == null || input.getCode().isBlank()) {
            throw new AttendanceBusinessException("假期类型编码不能为空");
        }
        if (input.getName() == null || input.getName().isBlank()) {
            throw new AttendanceBusinessException("假期类型名称不能为空");
        }
        if (mapper.findByCode(input.getCode().trim()).isPresent()) {
            throw new AttendanceBusinessException("假期类型编码已存在：" + input.getCode());
        }
        input.setId(null);
        input.setCode(input.getCode().trim());
        input.setCreatedAt(LocalDateTime.now());
        input.setUpdatedAt(LocalDateTime.now());
        mapper.insert(input);
        return ApiResponse.ok(input);
    }

    @SaCheckPermission("attendance:leave-type:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PutMapping("/{id}")
        public ApiResponse<LeaveType> update(@PathVariable("id") Long id, @RequestBody LeaveType input) {
        permission.requireAdminOrHr();
        LeaveType existing = mapper.selectById(id);
        if (existing == null) throw new AttendanceBusinessException("假期类型不存在：id=" + id);
        if (input.getCode() != null && !input.getCode().isBlank()
                && !input.getCode().trim().equals(existing.getCode())
                && mapper.findByCode(input.getCode().trim()).isPresent()) {
            throw new AttendanceBusinessException("假期类型编码已存在：" + input.getCode());
        }
        if (input.getCode() != null && !input.getCode().isBlank()) existing.setCode(input.getCode().trim());
        if (input.getName() != null) existing.setName(input.getName());
        existing.setEnabled(input.isEnabled());
        existing.setSortOrder(input.getSortOrder());
        existing.setNeedBalance(input.isNeedBalance());
        existing.setAnnualQuotaHours(input.getAnnualQuotaHours());
        existing.setAccrualRule(input.getAccrualRule());
        existing.setFlowCode(input.getFlowCode());
        existing.setNeedAttachment(input.isNeedAttachment());
        existing.setExpireRule(input.getExpireRule());
        existing.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(existing);
        // updateById 默认跳过 null 字段：定额/有效期规则清空成「不限额/无有效期」时，
        // 必须用 LambdaUpdateWrapper 显式 set null，否则刷新后旧值又回来（同考勤组清空成员的写法）。
        mapper.update(null, new LambdaUpdateWrapper<LeaveType>()
                .eq(LeaveType::getId, id)
                .set(LeaveType::getAnnualQuotaHours, existing.getAnnualQuotaHours())
                .set(LeaveType::getAccrualRule, existing.getAccrualRule())
                .set(LeaveType::getFlowCode, existing.getFlowCode())
                .set(LeaveType::getExpireRule, existing.getExpireRule()));
        return ApiResponse.ok(existing);
    }

    @SaCheckPermission("attendance:leave-type:delete")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @DeleteMapping("/{id}")
        public ApiResponse<Void> delete(@PathVariable("id") Long id) {
        permission.requireAdmin();
        LeaveType existing = mapper.selectById(id);
        if (existing == null) throw new AttendanceBusinessException("假期类型不存在：id=" + id);
        long used = leaveMapper.selectCount(new LambdaQueryWrapper<LeaveRecord>()
                .eq(LeaveRecord::getType, existing.getCode()));
        if (used > 0) {
            throw new AttendanceBusinessException("该假期类型已有 " + used + " 条请假记录引用，不能删除（可先停用）");
        }
        mapper.deleteById(id);
        return ApiResponse.ok();
    }
}
