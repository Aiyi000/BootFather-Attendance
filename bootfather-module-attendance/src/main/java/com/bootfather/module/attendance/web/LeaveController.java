package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.service.ForbiddenException;

import com.bootfather.module.attendance.service.AttendanceBusinessException;

import com.bootfather.module.attendance.mapper.LeaveMapper;
import com.bootfather.module.attendance.domain.LeaveRecord;
import com.bootfather.module.attendance.service.ApprovalService;
import com.bootfather.module.attendance.service.HolidayService;
import com.bootfather.module.attendance.service.PermissionService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/**
 * 请假记录查询与旧版请假接口（已迁移到审批流，见 ApprovalController）。
 *
 * 迁移说明：提交请假现在走 POST /api/approvals（type=LEAVE），最终批准时才生成
 * LeaveRecord 并扣假期余额；钉钉同步与演示种子直接建 APPROVED 的 LeaveRecord
 *（approvalId 为空），仍由本接口查询。
 * 为兼容旧前端/旧调用，保留以下端点：
 * - GET /api/leaves：已批准/待审批的请假记录列表（部门负责人仅见本部门）；
 * - POST /api/leaves：不再直接建单，内部转为提交一条 LEAVE 审批单；
 * - POST /api/leaves/{id}/approve|reject：若该记录关联审批单（approvalId 非空），
 *   则走审批流的批准/驳回；否则（种子/钉钉直建的单）直接改状态（批准时扣余额）。
 */
@RestController
@RequestMapping("/api/v1/plugins/attendance/leaves")
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class LeaveController {
    private final LeaveMapper repo;
    private final HolidayService holidayService;
    private final PermissionService permission;
    private final ApprovalService approvalService;

    LeaveController(LeaveMapper r, HolidayService h, PermissionService p, ApprovalService a) {
        this.repo = r; this.holidayService = h; this.permission = p; this.approvalService = a;
    }

    /** 请假列表：部门负责人只能看到本部门员工的请假。 */
    @SaCheckPermission("attendance:approval:read")
    @GetMapping
    public ApiResponse<List<LeaveRecord>> list() {
        List<LeaveRecord> all = repo.selectList(null);
        Set<Long> scoped = permission.scopedEmployeeIds();
        if (scoped == null) return ApiResponse.ok(all);
        return ApiResponse.ok(all.stream().filter(l -> scoped.contains(l.getEmployeeId())).toList());
    }

    /** 提交请假：已迁移到审批流，内部转为一条 LEAVE 审批单（员工提交 -> 部门负责人 -> 人事）。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping
        public ApiResponse<Object> create(@RequestBody LeaveRecord leave) {
        permission.requireEmployeeInScope(leave.getEmployeeId());
        return ApiResponse.ok(approvalService.submitLeaveRecord(leave));
    }

    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/approve")
        public ApiResponse<LeaveRecord> approve(@PathVariable("id") Long id) {
        LeaveRecord l = repo.selectById(id);
        if (l == null) throw new AttendanceBusinessException("请假记录不存在：id=" + id);
        permission.requireEmployeeInScope(l.getEmployeeId());
        if (l.getApprovalId() != null) {
            // 关联审批单：走审批流（当前登录人须是该单的当前审批人）
            approvalService.approve(l.getApprovalId(), "旧接口批准");
            return ApiResponse.ok(repo.selectById(id));
        }
        l.setStatus("APPROVED");
        com.bootfather.module.attendance.service.Db.save(repo, l);
        holidayService.deductOnApprove(l); // 批准即扣减假期余额
        return ApiResponse.ok(l);
    }

    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/reject")
        public ApiResponse<LeaveRecord> reject(@PathVariable("id") Long id) {
        LeaveRecord l = repo.selectById(id);
        if (l == null) throw new AttendanceBusinessException("请假记录不存在：id=" + id);
        permission.requireEmployeeInScope(l.getEmployeeId());
        if (l.getApprovalId() != null) {
            approvalService.reject(l.getApprovalId(), "旧接口驳回");
            return ApiResponse.ok(repo.selectById(id));
        }
        l.setStatus("REJECTED");
        com.bootfather.module.attendance.service.Db.save(repo, l);
        return ApiResponse.ok(l);
    }
}
