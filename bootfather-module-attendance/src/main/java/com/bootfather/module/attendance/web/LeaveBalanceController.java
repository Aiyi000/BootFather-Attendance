package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.service.ForbiddenException;

import com.bootfather.module.attendance.mapper.EmployeeMapper;
import com.bootfather.module.attendance.domain.EmployeeEntity;
import com.bootfather.module.attendance.domain.LeaveBalance;
import com.bootfather.module.attendance.domain.LeaveType;
import com.bootfather.module.attendance.service.HolidayService;
import com.bootfather.module.attendance.service.LeaveTypeService;
import com.bootfather.module.attendance.service.PermissionService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 通用假期余额：按员工 + 假期类型展示；重算仅管理员。 */
@RestController
@RequestMapping("/api/v1/plugins/attendance/leave-balances")
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class LeaveBalanceController {
    private final EmployeeMapper employeeRepo;
    private final HolidayService service;
    private final LeaveTypeService leaveTypeService;
    private final PermissionService permission;

    LeaveBalanceController(EmployeeMapper e, HolidayService s,
                           LeaveTypeService leaveTypeService, PermissionService p) {
        this.employeeRepo = e; this.service = s;
        this.leaveTypeService = leaveTypeService; this.permission = p;
    }

    /** 通用余额列表：?year=；部门负责人只见本部门。 */
    @SaCheckPermission("attendance:leave-balance:read")
    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list(@RequestParam(value = "year", required = false) Integer year) {
        int y = year == null ? LocalDate.now().getYear() : year;
        List<Map<String, Object>> out = new ArrayList<>();
        List<LeaveType> types = leaveTypeService.listAll().stream()
                .filter(LeaveType::isNeedBalance).toList();
        for (EmployeeEntity e : permission.filterEmployees(employeeRepo.selectList(null))) {
            for (LeaveType type : types) {
                LeaveBalance b = service.getOrCreateBalance(e.getId(), type.getCode(), y);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("employeeId", e.getId());
                m.put("userid", e.getDingtalkUserid());
                m.put("name", e.getName());
                m.put("deptName", e.getDeptName());
                m.put("year", y);
                m.put("leaveTypeCode", type.getCode());
                m.put("leaveTypeName", type.getName());
                m.put("totalHours", b.getTotalHours());
                m.put("usedHours", b.getUsedHours());
                m.put("remainingHours", b.getRemainingHours());
                out.add(m);
            }
        }
        return ApiResponse.ok(out);
    }

    /** 重算通用余额（全局操作，仅管理员；旧 /api/holiday-balances/recalculate 不动）。 */
    @SaCheckPermission("attendance:leave-balance:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/recalculate")
        public ApiResponse<List<LeaveBalance>> recalc(@RequestParam(value = "year", required = false) Integer year) {
        permission.requireAdmin();
        int y = year == null ? LocalDate.now().getYear() : year;
        return ApiResponse.ok(service.recalculateGeneric(y));
    }
}
