package com.bootfather.module.attendance.workflow;


/** 流程定义的一个版本（版本历史用）。 */
public class FlowVersionDto {
    private Long definitionId;
    private String version;
    private Integer isPublish; // 0 未发布 / 1 已发布 / 9 已失效
    private Integer activityStatus; // 0 挂起 / 1 激活
    private String versionState; // DESIGN 设计中 / ENABLED 启用中 / DISABLED 已停用 / HISTORY 历史版本
    private String createdAt;
    private String updatedAt;

    public Long getDefinitionId() { return definitionId; }
    public void setDefinitionId(Long definitionId) { this.definitionId = definitionId; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public Integer getIsPublish() { return isPublish; }
    public void setIsPublish(Integer isPublish) { this.isPublish = isPublish; }
    public Integer getActivityStatus() { return activityStatus; }
    public void setActivityStatus(Integer activityStatus) { this.activityStatus = activityStatus; }
    public String getVersionState() { return versionState; }
    public void setVersionState(String versionState) { this.versionState = versionState; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
