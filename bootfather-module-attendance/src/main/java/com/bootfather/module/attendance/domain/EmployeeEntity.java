package com.bootfather.module.attendance.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bootfather.core.framework.persistence.AuditableEntity;
import java.time.LocalDate;

/**
 * 考勤员工扩展档案（对应表 {@code bf_att_employee}）。
 *
 * <p>主数据对齐口径：部门/账号以平台 IAM 为准（deptId 指向 bf_iam_department 部门树、
 * iamUserId 指向 bf_iam_user 账号），本表只挂考勤特有字段。姓名在本表冗余存一份：
 * 普通员工可未建平台账号（iamUserId 为空），钉钉同步直接写本表；考勤展示以本表 name 为准。</p>
 */
@TableName("bf_att_employee")
public class EmployeeEntity extends AuditableEntity {

    /** 关联平台账号 bf_iam_user.id，未建号为 null */
    private Long iamUserId;
    /** 姓名（扩展表冗余，钉钉同步写此列） */
    private String name;
    /** 所属部门 bf_iam_department.id */
    private Long deptId;
    /** 钉钉 userid */
    private String dingtalkUserid;
    /** 钉钉 unionid（免登/扫码登录交汇点） */
    private String dingtalkUnionid;
    /** 手机号 */
    private String mobile;
    /** 入职日期（年假计算） */
    private LocalDate hireDate;
    /** 所属考勤组 bf_att_attendance_group.id，一人一组，null=未分组 */
    private Long groupId;
    /** 本部门内排班表行顺序（越小越靠前） */
    private Integer sortOrder;
    /** ACTIVE 在职 / DISABLED 停用 */
    private String status;
    /** 部门名（非表字段，审批/报表展示时由 IAM 目录填充）。 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String deptName;

    public Long getIamUserId() {
        return iamUserId;
    }

    public void setIamUserId(Long iamUserId) {
        this.iamUserId = iamUserId;
    }
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }
    public String getDingtalkUserid() {
        return dingtalkUserid;
    }

    public void setDingtalkUserid(String dingtalkUserid) {
        this.dingtalkUserid = dingtalkUserid;
    }
    public String getDingtalkUnionid() {
        return dingtalkUnionid;
    }

    public void setDingtalkUnionid(String dingtalkUnionid) {
        this.dingtalkUnionid = dingtalkUnionid;
    }
    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }
    public LocalDate getHireDate() {
        return hireDate;
    }

    public void setHireDate(LocalDate hireDate) {
        this.hireDate = hireDate;
    }
    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }
    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
}
