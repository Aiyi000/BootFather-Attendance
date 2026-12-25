package com.bootfather.module.attendance.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bootfather.core.framework.persistence.AuditableEntity;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 流程数据节点/子流程等待记录。对应表 bf_att_flow_data_record。 */
@TableName("bf_att_flow_data_record")
public class FlowDataRecord extends AuditableEntity {

    private String flowCode;
    private Long instanceId;
    private String recordKey;
    private String dataJson;

    public String getFlowCode() { return flowCode; }
    public void setFlowCode(String flowCode) { this.flowCode = flowCode; }
    public Long getInstanceId() { return instanceId; }
    public void setInstanceId(Long instanceId) { this.instanceId = instanceId; }
    public String getRecordKey() { return recordKey; }
    public void setRecordKey(String recordKey) { this.recordKey = recordKey; }
    public String getDataJson() { return dataJson; }
    public void setDataJson(String dataJson) { this.dataJson = dataJson; }
}
