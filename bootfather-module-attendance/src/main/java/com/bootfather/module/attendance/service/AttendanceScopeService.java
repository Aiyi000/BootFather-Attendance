package com.bootfather.module.attendance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bootfather.core.auth.model.AuthSubject;
import com.bootfather.core.auth.model.DataScopeLevel;
import com.bootfather.core.auth.satoken.AuthContextHelper;
import com.bootfather.core.framework.api.StandardErrorCode;
import com.bootfather.core.framework.exception.BootFatherException;
import com.bootfather.module.attendance.domain.EmployeeEntity;
import com.bootfather.module.attendance.mapper.EmployeeMapper;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * 考勤数据范围判定（迁移自原考勤系统 PermissionService 的范围语义，适配平台 RBAC）。
 *
 * <p>角色映射（原四角色 → 平台角色）：ADMIN→SUPER_ADMIN（ALL）、HR→HR（ALL，阶段 1 新建）、
 * DEPT_MANAGER→DEPT_MANAGER（平台口径 DEPT_AND_CHILDREN，本部门及下级——原系统部门是扁平的
 * 只含本部门，平台部门是树，范围随之含下级）、EMPLOYEE→STAFF_MEMBER（SELF_ONLY，仅本人档案）。
 * 多角色叠加时平台已按最宽数据范围展开 accessibleDeptIds，本工具在此基础上判定。</p>
 *
 * <p>注意原系统一条规则在排班阶段要保留：人事即使兼任部门负责人也不能改排班
 * （写权限按角色判，不按数据范围判）——阶段 2b 排班写接口用 {@link #isHr()} 单独拦。</p>
 */
@Service
public class AttendanceScopeService {

    public static final String ROLE_SUPER_ADMIN = "SUPER_ADMIN";
    public static final String ROLE_HR = "HR";
    public static final String ROLE_DEPT_MANAGER = "DEPT_MANAGER";
    public static final String ROLE_STAFF = "STAFF_MEMBER";

    private final EmployeeMapper employeeMapper;

    public AttendanceScopeService(EmployeeMapper employeeMapper) {
        this.employeeMapper = employeeMapper;
    }

    /** 当前登录主体（未登录抛 401）。 */
    public AuthSubject me() {
        return AuthContextHelper.requireSubject();
    }

    public boolean hasRole(String roleCode) {
        List<String> roles = me().roles();
        return roles != null && roles.contains(roleCode);
    }

    public boolean isSuperAdmin() {
        return hasRole(ROLE_SUPER_ADMIN);
    }

    public boolean isHr() {
        return hasRole(ROLE_HR);
    }

    /** 超级管理员或人事（原 ADMIN/HR：全部数据可看、维护类可增改）。 */
    public boolean isAdminOrHr() {
        return isSuperAdmin() || isHr();
    }

    public boolean isDeptManager() {
        return hasRole(ROLE_DEPT_MANAGER);
    }

    /** 是否全部数据可见（超级管理员/人事，或数据范围为 ALL）。 */
    public boolean isAllVisible() {
        return isAdminOrHr() || me().dataScope() == DataScopeLevel.ALL;
    }

    /** 是否仅本人可见（普通员工口径：非全部可见且无部门范围）。 */
    public boolean isSelfOnly() {
        return !isAllVisible() && deptScopeIds().isEmpty();
    }

    /**
     * 可见部门 id 集合：全部可见返回 null；部门负责人返回平台展开的
     * accessibleDeptIds（本部门及下级，展开为空时退回本人部门）；
     * 普通员工返回空集（只看自己，不按部门放行）。
     * 负责人却无部门（脏数据）返回空集——宁可收紧不可放宽（原系统同口径）。
     */
    public Set<Long> deptScopeIds() {
        if (isAllVisible()) {
            return null;
        }
        AuthSubject subject = me();
        Set<Long> accessible = subject.accessibleDeptIds();
        if (accessible != null && !accessible.isEmpty()) {
            return accessible;
        }
        if (isDeptManager() && subject.departmentId() != null) {
            return Set.of(subject.departmentId());
        }
        return Set.of();
    }

    /** 本人关联的员工档案 id：按 iam_user_id 关联，解析不到返回 null。 */
    public Long selfEmployeeId() {
        EmployeeEntity self = employeeMapper.selectOne(new LambdaQueryWrapper<EmployeeEntity>()
                .eq(EmployeeEntity::getIamUserId, me().userId())
                .last("LIMIT 1"));
        return self == null ? null : self.getId();
    }

    /** 是否在当前用户可见范围内（全部可见 / 本部门及下级 / 仅本人）。 */
    public boolean inScope(EmployeeEntity employee) {
        if (employee == null) {
            return false;
        }
        if (isAllVisible()) {
            return true;
        }
        Set<Long> deptIds = deptScopeIds();
        if (!deptIds.isEmpty()) {
            return employee.getDeptId() != null && deptIds.contains(employee.getDeptId());
        }
        Long selfId = selfEmployeeId();
        return selfId != null && selfId.equals(employee.getId());
    }

    /** 部门是否在可见范围内（普通员工只认本人档案所在部门）。 */
    public boolean inScopeDept(Long deptId) {
        if (deptId == null) {
            return isAllVisible();
        }
        if (isAllVisible()) {
            return true;
        }
        Set<Long> deptIds = deptScopeIds();
        if (!deptIds.isEmpty()) {
            return deptIds.contains(deptId);
        }
        Long selfId = selfEmployeeId();
        if (selfId == null) {
            return false;
        }
        EmployeeEntity self = employeeMapper.selectById(selfId);
        return self != null && deptId.equals(self.getDeptId());
    }

    public void requireEmployeeInScope(Long employeeId) {
        EmployeeEntity employee = employeeMapper.selectById(employeeId);
        if (employee == null) {
            throw new BootFatherException(StandardErrorCode.BAD_REQUEST, "员工不存在：id=" + employeeId);
        }
        if (!inScope(employee)) {
            throw new BootFatherException(StandardErrorCode.AUTH_FORBIDDEN, "无权操作其他部门的员工数据");
        }
    }

    public void requireEmployeesInScope(Collection<Long> employeeIds) {
        for (Long id : employeeIds) {
            requireEmployeeInScope(id);
        }
    }

    /** 可见员工 id 集合：全部可见返回 null；部门范围按部门查；仅本人返回单元素或空集。 */
    public Set<Long> scopedEmployeeIds() {
        if (isAllVisible()) {
            return null;
        }
        Set<Long> deptIds = deptScopeIds();
        if (!deptIds.isEmpty()) {
            return employeeMapper.selectList(new LambdaQueryWrapper<EmployeeEntity>()
                            .in(EmployeeEntity::getDeptId, deptIds))
                    .stream().map(EmployeeEntity::getId).collect(Collectors.toSet());
        }
        Long selfId = selfEmployeeId();
        return selfId == null ? Set.of() : Set.of(selfId);
    }

    /** 按可见范围过滤员工列表（原 filterEmployees 语义）。 */
    public List<EmployeeEntity> filterEmployees(List<EmployeeEntity> all) {
        if (isAllVisible()) {
            return all;
        }
        Set<Long> ids = scopedEmployeeIds();
        return all.stream().filter(e -> ids.contains(e.getId())).toList();
    }
}
