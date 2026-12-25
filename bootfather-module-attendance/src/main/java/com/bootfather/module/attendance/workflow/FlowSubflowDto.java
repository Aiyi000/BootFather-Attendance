package com.bootfather.module.attendance.workflow;


import java.util.Map;

/**
 * 子流程节点配置 —— 宜搭“子流程”节点：触发本系统内另一个申请类型的流程。
 * targetFlowCode：子流程的 flowCode（如 overtime-approval）。
 * fieldMapping：父流程字段 → 子流程字段（如 days→hours 的映射，键为父流程变量名，值为子流程变量名）。
 * waitForChild：true 等子流程办结后再继续父流程；false 启动子流程后父流程立即继续。
 * autoSubmit：true 子流程自动提交；false 子流程创建为草稿，需人工在审批页提交。
 * 限制（与宜搭一致）：一个父流程最多 3 个子流程节点，嵌套最多 2 层（子流程自身不能再含子流程节点）。
 */
public class FlowSubflowDto {
    private String targetFlowCode;
    private Map<String, String> fieldMapping;
    private boolean waitForChild;
    private boolean autoSubmit;

    public String getTargetFlowCode() { return targetFlowCode; }
    public FlowSubflowDto setTargetFlowCode(String targetFlowCode) { this.targetFlowCode = targetFlowCode; return this; }
    public Map<String, String> getFieldMapping() { return fieldMapping; }
    public FlowSubflowDto setFieldMapping(Map<String, String> fieldMapping) { this.fieldMapping = fieldMapping; return this; }
    public boolean isWaitForChild() { return waitForChild; }
    public boolean getWaitForChild() { return waitForChild; }
    public FlowSubflowDto setWaitForChild(boolean waitForChild) { this.waitForChild = waitForChild; return this; }
    public boolean isAutoSubmit() { return autoSubmit; }
    public boolean getAutoSubmit() { return autoSubmit; }
    public FlowSubflowDto setAutoSubmit(boolean autoSubmit) { this.autoSubmit = autoSubmit; return this; }
}
