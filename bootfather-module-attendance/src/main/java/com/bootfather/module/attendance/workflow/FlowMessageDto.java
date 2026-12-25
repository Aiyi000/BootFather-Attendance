package com.bootfather.module.attendance.workflow;


import java.util.List;

/** 消息通知节点配置 —— 宜搭“消息通知”节点：流程到达该节点时发送站内通知并记录。 */
public class FlowMessageDto {
    /** 收件人类型：USER 指定成员 / ROLE 指定角色 / FIELD 表单内成员字段 */
    private String recipientsType;
    private List<Long> userIds;
    private String role;
    private String field;
    /** 通知内容（支持 ${applicantName}、${typeName}、${durationHours} 等占位符） */
    private String content;
    /** 触发时机：NODE 到达节点时（默认）/ START 流程开始 / END 流程结束 */
    private String triggerStage;

    public String getRecipientsType() { return recipientsType; }
    public FlowMessageDto setRecipientsType(String recipientsType) { this.recipientsType = recipientsType; return this; }
    public List<Long> getUserIds() { return userIds; }
    public FlowMessageDto setUserIds(List<Long> userIds) { this.userIds = userIds; return this; }
    public String getRole() { return role; }
    public FlowMessageDto setRole(String role) { this.role = role; return this; }
    public String getField() { return field; }
    public FlowMessageDto setField(String field) { this.field = field; return this; }
    public String getContent() { return content; }
    public FlowMessageDto setContent(String content) { this.content = content; return this; }
    public String getTriggerStage() { return triggerStage; }
    public FlowMessageDto setTriggerStage(String triggerStage) { this.triggerStage = triggerStage; return this; }
}
