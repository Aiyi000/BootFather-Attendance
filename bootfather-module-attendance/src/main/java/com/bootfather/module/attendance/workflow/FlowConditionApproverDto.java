package com.bootfather.module.attendance.workflow;


import java.util.List;

/**
 * 条件审批人 DTO —— 审批/办理节点的“条件模式”：满足 groups 时用 step 的审批人，否则用节点默认审批人。
 * 多个条件审批人按顺序匹配，第一个满足的生效（宜搭“多条件模式”，自上而下第一个匹配胜出）。
 */
public class FlowConditionApproverDto {
    /** 条件组列表（OR；组内 AND）。空表示默认审批人（不应出现，默认审批人就是节点本身）。 */
    private List<FlowConditionGroupDto> groups;
    /** 该条件下的审批人节点（只用其 ruleType/role/userIds/multiMode，不含分支） */
    private FlowStepDto step;

    public List<FlowConditionGroupDto> getGroups() { return groups; }
    public FlowConditionApproverDto setGroups(List<FlowConditionGroupDto> groups) { this.groups = groups; return this; }
    public FlowStepDto getStep() { return step; }
    public FlowConditionApproverDto setStep(FlowStepDto step) { this.step = step; return this; }
}
