package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.service.ForbiddenException;

import com.bootfather.module.attendance.mapper.AttendanceGroupMapper;
import com.bootfather.module.attendance.mapper.EmployeeMapper;
import com.bootfather.module.attendance.mapper.IamDirectoryMapper;
import com.bootfather.module.attendance.domain.AttendanceGroupEntity;
import com.bootfather.module.attendance.domain.EmployeeEntity;
import com.bootfather.module.attendance.domain.OvertimePolicyEntity;
import com.bootfather.module.attendance.service.OvertimePolicyService;
import com.bootfather.module.attendance.service.PermissionService;
import com.bootfather.module.attendance.workflow.FlowDefinitionDto;
import com.bootfather.module.attendance.workflow.FlowDefinitionService;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 考勤组加班策略：列表公开给登录用户；配置仅 ADMIN/HR。 */
@RestController
@RequestMapping("/api/v1/plugins/attendance/overtime-policies")
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OvertimePolicyController {
    private final AttendanceGroupMapper groupMapper;
    private final OvertimePolicyService policyService;
    private final EmployeeMapper employeeMapper;
    private final PermissionService permission;
    private final FlowDefinitionService flowService;
    private final IamDirectoryMapper iam;

    OvertimePolicyController(AttendanceGroupMapper groupMapper, OvertimePolicyService policyService,
                             EmployeeMapper employeeMapper, PermissionService permission,
                             FlowDefinitionService flowService, IamDirectoryMapper iam) {
        this.groupMapper = groupMapper;
        this.policyService = policyService;
        this.employeeMapper = employeeMapper;
        this.permission = permission;
        this.flowService = flowService;
        this.iam = iam;
    }

    /** 全部考勤组 + 策略：无策略的组返回默认 MANUAL。 */
    @SaCheckPermission("attendance:overtime-policy:read")
    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (AttendanceGroupEntity g : groupMapper.selectList(null)) {
            OvertimePolicyEntity p = policyService.getPolicy(g.getId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("groupId", g.getId());
            m.put("groupName", g.getName());
            m.put("deptName", g.getDeptId() == null ? null : iam.deptNameById(g.getDeptId()));
            m.put("convertMode", p.getConvertMode());
            m.put("ratioWeekday", p.getRatioWeekday());
            m.put("ratioWeekend", p.getRatioWeekend());
            m.put("ratioHoliday", p.getRatioHoliday());
            out.add(m);
        }
        return ApiResponse.ok(out);
    }

    /** 当前登录员工的有效策略（移动端提示用）：{mode, ratioWeekday, ratioWeekend, ratioHoliday, source}。 */
    @SaCheckPermission("attendance:overtime-policy:read")
    @GetMapping("/effective")
    public ApiResponse<Map<String, Object>> effective() {
        EmployeeEntity employee = null;
        try {
            var me = permission.me();
            if (me.employeeId() != null) employee = employeeMapper.selectById(me.employeeId());
            if (employee == null) employee = employeeMapper.findByUserid(me.username()).orElse(null);
        } catch (Exception ignored) {
            // 未关联员工档案时返回全局默认
        }
        Map<String, Object> out = new LinkedHashMap<>(policyService.effectiveFor(employee));
        String source = "DEFAULT";
        FlowDefinitionDto overtimeDef = flowService.getByFlowCode("overtime-approval");
        String override = overtimeDef == null ? null : overtimeDef.getOvertimeConvertMode();
        if (override != null && !override.isBlank() && !"FOLLOW".equals(override)) {
            out.put("mode", override);
            source = "FLOW_OVERRIDE";
        } else if (employee != null && employee.getGroupId() != null) {
            source = "GROUP";
        }
        out.put("source", source);
        return ApiResponse.ok(out);
    }

    @SaCheckPermission("attendance:overtime-policy:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PutMapping("/{groupId}")
        public ApiResponse<OvertimePolicyEntity> update(@PathVariable("groupId") Long groupId,
                                 @RequestBody OvertimePolicyEntity input) {
        permission.requireAdminOrHr();
        input.setGroupId(groupId);
        return ApiResponse.ok(policyService.savePolicy(input));
    }
}
