package com.bootfather.module.attendance.workflow;


import java.util.List;

/**
 * 发送邮件节点配置 —— 宜搭“邮件通知”节点。
 * 本系统未配置邮件发件服务时，节点执行时不真实发信，只把“应发邮件”写入操作日志和通知记录（见 README）。
 */
public class FlowEmailDto {
    /** 收件人类型：USER 指定成员 / ROLE 指定角色 / FIELD 表单内成员字段 */
    private String recipientsType;
    private List<Long> userIds;
    private String role;
    private String field;
    private String subject;
    private String content;

    public String getRecipientsType() { return recipientsType; }
    public FlowEmailDto setRecipientsType(String recipientsType) { this.recipientsType = recipientsType; return this; }
    public List<Long> getUserIds() { return userIds; }
    public FlowEmailDto setUserIds(List<Long> userIds) { this.userIds = userIds; return this; }
    public String getRole() { return role; }
    public FlowEmailDto setRole(String role) { this.role = role; return this; }
    public String getField() { return field; }
    public FlowEmailDto setField(String field) { this.field = field; return this; }
    public String getSubject() { return subject; }
    public FlowEmailDto setSubject(String subject) { this.subject = subject; return this; }
    public String getContent() { return content; }
    public FlowEmailDto setContent(String content) { this.content = content; return this; }
}
