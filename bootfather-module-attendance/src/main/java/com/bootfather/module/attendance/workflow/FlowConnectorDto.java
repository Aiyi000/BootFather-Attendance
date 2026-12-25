package com.bootfather.module.attendance.workflow;


import java.util.Map;

/**
 * 连接器节点配置 —— 宜搭“连接器”节点 / 第三方服务审批人。
 * 本系统未接入任何第三方连接器：配置只保存，运行时跳过该节点并写入一条操作日志（见 README）。
 * service：连接器服务名（如 dingtalk / feishu）；config：连接器参数（键值对）。
 */
public class FlowConnectorDto {
    private String service;
    private Map<String, String> config;

    public String getService() { return service; }
    public FlowConnectorDto setService(String service) { this.service = service; return this; }
    public Map<String, String> getConfig() { return config; }
    public FlowConnectorDto setConfig(Map<String, String> config) { this.config = config; return this; }
}
