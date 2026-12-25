package com.bootfather.module.attendance.workflow;


/**
 * 卡片节点配置 —— 宜搭“卡片节点”：向一个群组发送一张流程卡片（简化实现：卡片记录展示在审批详情里，并发一条通知）。
 * action：SEND 发送卡片 / UPDATE 更新已发送卡片的状态或内容（update 时用 cardId 定位）。
 */
public class FlowCardDto {
    private String group;
    private String title;
    private String content;
    private String action;
    private Long cardId;

    public String getGroup() { return group; }
    public FlowCardDto setGroup(String group) { this.group = group; return this; }
    public String getTitle() { return title; }
    public FlowCardDto setTitle(String title) { this.title = title; return this; }
    public String getContent() { return content; }
    public FlowCardDto setContent(String content) { this.content = content; return this; }
    public String getAction() { return action; }
    public FlowCardDto setAction(String action) { this.action = action; return this; }
    public Long getCardId() { return cardId; }
    public FlowCardDto setCardId(Long cardId) { this.cardId = cardId; return this; }
}
