package com.bootfather.module.attendance.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bootfather.core.framework.persistence.AuditableEntity;
import java.time.LocalDate;

/**
 * 加班转换记录（对应表 {@code bf_att_overtime_conversion}，本阶段占位）。
 * 审批阶段 2c 接转换决策链写入；本阶段月报「加班转工时」列读 DECIDED 行的 workHours。
 */
@TableName("bf_att_overtime_conversion")
public class OvertimeConversionEntity extends AuditableEntity {

    /** bf_att_employee.id */
    private Long employeeId;
    /** 加班审批单 id（2c 接） */
    private Long approvalId;
    /** 加班日期（月报归属月） */
    private LocalDate workDate;
    /** WEEKDAY/WEEKEND/HOLIDAY */
    private String subType;
    /** 加班小时 */
    private Double overtimeHours;
    /** 折算倍率 */
    private Double ratio;
    /** 转调休小时 */
    private Double compOffHours;
    /** 转工时小时 */
    private Double workHours;
    /** PENDING/DECIDED */
    private String status;

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }
    public Long getApprovalId() {
        return approvalId;
    }

    public void setApprovalId(Long approvalId) {
        this.approvalId = approvalId;
    }
    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }
    public String getSubType() {
        return subType;
    }

    public void setSubType(String subType) {
        this.subType = subType;
    }
    public Double getOvertimeHours() {
        return overtimeHours;
    }

    public void setOvertimeHours(Double overtimeHours) {
        this.overtimeHours = overtimeHours;
    }
    public Double getRatio() {
        return ratio;
    }

    public void setRatio(Double ratio) {
        this.ratio = ratio;
    }
    public Double getCompOffHours() {
        return compOffHours;
    }

    public void setCompOffHours(Double compOffHours) {
        this.compOffHours = compOffHours;
    }
    public Double getWorkHours() {
        return workHours;
    }

    public void setWorkHours(Double workHours) {
        this.workHours = workHours;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
