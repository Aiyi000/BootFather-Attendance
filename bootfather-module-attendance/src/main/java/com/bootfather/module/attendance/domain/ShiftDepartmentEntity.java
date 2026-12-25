package com.bootfather.module.attendance.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bootfather.core.framework.persistence.AuditableEntity;

/**
 * 班次适用部门关联（对应表 {@code bf_att_shift_department}）。
 *
 * <p>allDepartments=false 的班次才在这里有行；deptId 为 IAM 部门 id
 * （原考勤系统存部门名，平台部门是树、会改名，必须存 id）。</p>
 */
@TableName("bf_att_shift_department")
public class ShiftDepartmentEntity extends AuditableEntity {

    /** 班次 id */
    private Long shiftId;
    /** IAM 部门 id */
    private Long deptId;

    public Long getShiftId() {
        return shiftId;
    }

    public void setShiftId(Long shiftId) {
        this.shiftId = shiftId;
    }
    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }
}
