-- BootFather 考勤插件 V18 — WarmFlow 审批子系统（PostgreSQL 17）
-- 四类申请（请假/加班/出差/补卡）+ 假期类型/余额 + 调休发放 + 站内通知 + 流程评论/数据。
-- WarmFlow 引擎表 flow_* 不加 bf_att_ 前缀：引擎实体 @TableName 固定为 flow_*，
-- 改名需改引擎映射，故按 1.8.9 实体字段原样建表（与原考勤系统 schema.sql 同口径）。
-- 默认审批流程定义不写 SQL 种子：由 WarmFlowDefinitionSeeder 启动时导入模块内
-- flow/*.json 并发布（引擎 importJson 生成节点/连线行，SQL 手写易与引擎版本脱节）。
-- 唯一性（假期类型 code 等）由 Service 校验，逻辑删除表不用物理唯一键（同 V15-V17 口径）。

CREATE TABLE IF NOT EXISTS bf_att_approval (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    applicant_id BIGINT DEFAULT NULL,
    applicant_name VARCHAR(64) DEFAULT NULL,
    dept_id BIGINT DEFAULT NULL,
    dept_name VARCHAR(64) DEFAULT NULL,
    type VARCHAR(32) DEFAULT NULL,
    sub_type VARCHAR(32) DEFAULT NULL,
    start_time TIMESTAMP DEFAULT NULL,
    end_time TIMESTAMP DEFAULT NULL,
    duration_hours DOUBLE NOT NULL DEFAULT 0,
    reason VARCHAR(1000) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    current_step VARCHAR(64) NOT NULL DEFAULT '',
    leave_id BIGINT DEFAULT NULL,
    flow_instance_id BIGINT DEFAULT NULL,
    flow_code VARCHAR(64) DEFAULT NULL,
    makeup_date DATE DEFAULT NULL,
    punch_time TIME DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_leave_record (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    employee_id BIGINT DEFAULT NULL,
    start_date DATE DEFAULT NULL,
    end_date DATE DEFAULT NULL,
    type VARCHAR(32) DEFAULT NULL,
    hours DOUBLE NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    reason VARCHAR(1000) DEFAULT NULL,
    approval_id BIGINT DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_leave_type (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    code VARCHAR(32) DEFAULT NULL,
    name VARCHAR(64) DEFAULT NULL,
    enabled SMALLINT NOT NULL DEFAULT 1,
    sort_order INT NOT NULL DEFAULT 0,
    need_balance SMALLINT NOT NULL DEFAULT 0,
    annual_quota_hours DOUBLE DEFAULT NULL,
    accrual_rule VARCHAR(32) DEFAULT NULL,
    flow_code VARCHAR(64) DEFAULT NULL,
    need_attachment SMALLINT NOT NULL DEFAULT 0,
    expire_rule VARCHAR(512) DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_leave_balance (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    employee_id BIGINT DEFAULT NULL,
    leave_type_code VARCHAR(32) DEFAULT NULL,
    balance_year INT NOT NULL DEFAULT 0,
    total_hours DOUBLE NOT NULL DEFAULT 0,
    used_hours DOUBLE NOT NULL DEFAULT 0,
    remaining_hours DOUBLE NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_holiday_balance (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    employee_id BIGINT DEFAULT NULL,
    balance_year INT NOT NULL DEFAULT 0,
    annual_total DOUBLE NOT NULL DEFAULT 0,
    annual_used DOUBLE NOT NULL DEFAULT 0,
    annual_remaining DOUBLE NOT NULL DEFAULT 0,
    sick_used DOUBLE NOT NULL DEFAULT 0,
    personal_used DOUBLE NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_comp_off_grant (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    employee_id BIGINT DEFAULT NULL,
    conversion_id BIGINT DEFAULT NULL,
    approval_id BIGINT DEFAULT NULL,
    total_hours DOUBLE NOT NULL DEFAULT 0,
    remaining_hours DOUBLE NOT NULL DEFAULT 0,
    granted_at TIMESTAMP DEFAULT NULL,
    expires_at TIMESTAMP DEFAULT NULL,
    expiry_notified SMALLINT NOT NULL DEFAULT 0,
    expired SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_notification (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    user_id BIGINT DEFAULT NULL,
    type VARCHAR(32) DEFAULT NULL,
    title VARCHAR(255) DEFAULT NULL,
    content VARCHAR(2000) DEFAULT NULL,
    approval_id BIGINT DEFAULT NULL,
    read_flag SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_flow_comment (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    approval_id BIGINT DEFAULT NULL,
    user_id BIGINT DEFAULT NULL,
    user_name VARCHAR(64) DEFAULT NULL,
    content VARCHAR(2000) DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_flow_data_record (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    flow_code VARCHAR(64) DEFAULT NULL,
    instance_id BIGINT DEFAULT NULL,
    record_key VARCHAR(128) DEFAULT NULL,
    data_json TEXT DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_bf_att_appr_applicant ON bf_att_approval (tenant_id, applicant_id, id);
CREATE INDEX IF NOT EXISTS idx_bf_att_appr_status ON bf_att_approval (tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_bf_att_appr_flow ON bf_att_approval (tenant_id, flow_instance_id);
CREATE INDEX IF NOT EXISTS idx_bf_att_appr_dept ON bf_att_approval (tenant_id, dept_name, status);
CREATE INDEX IF NOT EXISTS idx_bf_att_leave_emp ON bf_att_leave_record (tenant_id, employee_id, status);
CREATE INDEX IF NOT EXISTS idx_bf_att_leave_approval ON bf_att_leave_record (tenant_id, approval_id);
CREATE INDEX IF NOT EXISTS idx_bf_att_leave_range ON bf_att_leave_record (tenant_id, status, start_date, end_date);
CREATE INDEX IF NOT EXISTS idx_bf_att_ltype_code ON bf_att_leave_type (tenant_id, code);
CREATE INDEX IF NOT EXISTS idx_bf_att_lbal_emp ON bf_att_leave_balance (tenant_id, employee_id, leave_type_code, balance_year);
CREATE INDEX IF NOT EXISTS idx_bf_att_hbal_emp ON bf_att_holiday_balance (tenant_id, employee_id, balance_year);
CREATE INDEX IF NOT EXISTS idx_bf_att_grant_emp ON bf_att_comp_off_grant (tenant_id, employee_id, expired, expires_at);
CREATE INDEX IF NOT EXISTS idx_bf_att_grant_conv ON bf_att_comp_off_grant (tenant_id, conversion_id);
CREATE INDEX IF NOT EXISTS idx_bf_att_notif_user ON bf_att_notification (tenant_id, user_id, read_flag, id);
CREATE INDEX IF NOT EXISTS idx_bf_att_fcomment_appr ON bf_att_flow_comment (tenant_id, approval_id, id);
CREATE INDEX IF NOT EXISTS idx_bf_att_fdata_key ON bf_att_flow_data_record (tenant_id, record_key);
CREATE INDEX IF NOT EXISTS idx_bf_att_fdata_inst ON bf_att_flow_data_record (tenant_id, instance_id);

-- 加班转换表补决策链字段（V17 占位表）
ALTER TABLE bf_att_overtime_conversion ADD COLUMN IF NOT EXISTS dept_id BIGINT;
ALTER TABLE bf_att_overtime_conversion ADD COLUMN IF NOT EXISTS dept_name VARCHAR(64);
ALTER TABLE bf_att_overtime_conversion ADD COLUMN IF NOT EXISTS mode VARCHAR(32);
ALTER TABLE bf_att_overtime_conversion ADD COLUMN IF NOT EXISTS decided_by BIGINT;
ALTER TABLE bf_att_overtime_conversion ADD COLUMN IF NOT EXISTS decided_at TIMESTAMP;
ALTER TABLE bf_att_overtime_conversion ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP;

-- WarmFlow 1.8.9 引擎表（flow_*，不加前缀，理由见文件头；LONGTEXT->TEXT、DATETIME->TIMESTAMP）
CREATE TABLE IF NOT EXISTS flow_definition (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    create_by VARCHAR(64) NULL,
    update_by VARCHAR(64) NULL,
    tenant_id VARCHAR(64) NULL,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    flow_code VARCHAR(64) NULL,
    flow_name VARCHAR(128) NULL,
    model_value VARCHAR(64) NULL,
    category VARCHAR(64) NULL,
    version VARCHAR(32) NULL,
    is_publish INT NULL,
    form_custom VARCHAR(8) NULL,
    form_path VARCHAR(255) NULL,
    activity_status INT NULL,
    listener_type VARCHAR(255) NULL,
    listener_path VARCHAR(1024) NULL,
    ext TEXT NULL,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_instance (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    create_by VARCHAR(64) NULL,
    update_by VARCHAR(64) NULL,
    tenant_id VARCHAR(64) NULL,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    definition_id BIGINT NULL,
    flow_name VARCHAR(128) NULL,
    business_id VARCHAR(64) NULL,
    node_type INT NULL,
    node_code VARCHAR(64) NULL,
    node_name VARCHAR(128) NULL,
    variable TEXT NULL,
    flow_status VARCHAR(8) NULL,
    activity_status INT NULL,
    form_custom VARCHAR(8) NULL,
    form_path VARCHAR(255) NULL,
    def_json TEXT NULL,
    ext TEXT NULL,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_node (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    create_by VARCHAR(64) NULL,
    update_by VARCHAR(64) NULL,
    tenant_id VARCHAR(64) NULL,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    node_type INT NULL,
    definition_id BIGINT NULL,
    node_code VARCHAR(64) NULL,
    node_name VARCHAR(128) NULL,
    permission_flag VARCHAR(1024) NULL,
    node_ratio VARCHAR(64) NULL,
    coordinate VARCHAR(64) NULL,
    version VARCHAR(32) NULL,
    any_node_skip VARCHAR(8) NULL,
    listener_type VARCHAR(255) NULL,
    listener_path VARCHAR(1024) NULL,
    form_custom VARCHAR(8) NULL,
    form_path VARCHAR(255) NULL,
    ext TEXT NULL,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_skip (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    create_by VARCHAR(64) NULL,
    update_by VARCHAR(64) NULL,
    tenant_id VARCHAR(64) NULL,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    definition_id BIGINT NULL,
    node_id BIGINT NULL,
    now_node_code VARCHAR(64) NULL,
    now_node_type INT NULL,
    next_node_code VARCHAR(64) NULL,
    next_node_type INT NULL,
    skip_name VARCHAR(128) NULL,
    skip_type VARCHAR(32) NULL,
    skip_condition VARCHAR(1024) NULL,
    coordinate VARCHAR(64) NULL,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_task (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    create_by VARCHAR(64) NULL,
    update_by VARCHAR(64) NULL,
    tenant_id VARCHAR(64) NULL,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    definition_id BIGINT NULL,
    instance_id BIGINT NULL,
    flow_name VARCHAR(128) NULL,
    business_id VARCHAR(64) NULL,
    node_code VARCHAR(64) NULL,
    node_name VARCHAR(128) NULL,
    node_type INT NULL,
    flow_status VARCHAR(8) NULL,
    form_custom VARCHAR(8) NULL,
    form_path VARCHAR(255) NULL,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_his_task (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    tenant_id VARCHAR(64) NULL,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    definition_id BIGINT NULL,
    flow_name VARCHAR(128) NULL,
    instance_id BIGINT NULL,
    task_id BIGINT NULL,
    cooperate_type INT NULL,
    business_id VARCHAR(64) NULL,
    node_code VARCHAR(64) NULL,
    node_name VARCHAR(128) NULL,
    node_type INT NULL,
    target_node_code VARCHAR(64) NULL,
    target_node_name VARCHAR(128) NULL,
    approver VARCHAR(64) NULL,
    collaborator VARCHAR(1024) NULL,
    skip_type VARCHAR(32) NULL,
    flow_status VARCHAR(8) NULL,
    message TEXT NULL,
    variable TEXT NULL,
    ext TEXT NULL,
    form_custom VARCHAR(8) NULL,
    form_path VARCHAR(255) NULL,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    create_by VARCHAR(64) NULL,
    update_by VARCHAR(64) NULL,
    tenant_id VARCHAR(64) NULL,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    type VARCHAR(8) NULL,
    processed_by VARCHAR(64) NULL,
    associated BIGINT NULL,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS flow_form (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    create_by VARCHAR(64) NULL,
    update_by VARCHAR(64) NULL,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    form_code VARCHAR(64) NULL,
    form_name VARCHAR(128) NULL,
    version VARCHAR(32) NULL,
    is_publish INT NULL,
    form_type INT NULL,
    form_path VARCHAR(255) NULL,
    form_content TEXT NULL,
    ext TEXT NULL,
    tenant_id VARCHAR(64) NULL,
    PRIMARY KEY (id)
);

-- 8 种假期类型种子（业务种子 ID 9851+ 号段）
INSERT INTO bf_att_leave_type (id, tenant_id, code, name, enabled, sort_order, need_balance, annual_quota_hours, accrual_rule, flow_code, need_attachment, expire_rule) VALUES
    (9851, 0, 'ANNUAL', '年假', 1, 1, 1, NULL, 'BY_SENIORITY', 'leave-approval', 0, NULL),
    (9852, 0, 'COMP_OFF', '调休假', 1, 2, 1, 0, 'FROM_OVERTIME', 'leave-approval', 0, '{"months":12,"notifyBeforeDays":7}'),
    (9853, 0, 'MARRIAGE', '婚假', 1, 3, 1, 24, 'FIXED', 'marriage-approval', 0, NULL),
    (9854, 0, 'MATERNITY', '产假', 1, 4, 1, 784, 'FIXED', 'maternity-approval', 0, NULL),
    (9855, 0, 'BEREAVEMENT', '丧假', 1, 5, 1, 24, 'FIXED', 'bereavement-approval', 0, NULL),
    (9856, 0, 'SICK', '病假', 1, 6, 0, NULL, NULL, 'leave-approval', 1, NULL),
    (9857, 0, 'PERSONAL', '事假', 1, 7, 0, NULL, NULL, 'leave-approval', 0, NULL),
    (9858, 0, 'OTHER', '其他', 1, 8, 0, NULL, NULL, 'leave-approval', 0, NULL) ON CONFLICT DO NOTHING;

-- 菜单/权限（权限 ID 457+ 号段，接 V17 的 451..456）
INSERT INTO bf_iam_permission (id, tenant_id, parent_id, perm_code, perm_name, perm_type, route_path, component_path, icon, sort_order, visible, status) VALUES
    (457, 0, 440, 'attendance:approval:read', '我的申请与审批', 'MENU', '/attendance/approvals', 'attendance/ApprovalListView', 'ClipboardList', 8, 1, 'ACTIVE'),
    (458, 0, 457, 'attendance:approval:write', '提交与审批处理', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (459, 0, 440, 'attendance:flow:read', '流程定制', 'MENU', '/attendance/flows', 'attendance/FlowDesignerView', 'Workflow', 9, 1, 'ACTIVE'),
    (460, 0, 459, 'attendance:flow:write', '流程发布维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (461, 0, 440, 'attendance:leave-type:read', '假期类型', 'MENU', '/attendance/leave-types', 'attendance/LeaveTypeView', 'Palmtree', 10, 1, 'ACTIVE'),
    (462, 0, 461, 'attendance:leave-type:write', '假期类型维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (463, 0, 461, 'attendance:leave-type:delete', '假期类型删除', 'BUTTON', NULL, NULL, NULL, 2, 0, 'ACTIVE'),
    (464, 0, 440, 'attendance:leave-balance:read', '假期余额', 'MENU', '/attendance/leave-balances', 'attendance/LeaveBalanceView', 'Scale', 11, 1, 'ACTIVE'),
    (465, 0, 464, 'attendance:leave-balance:write', '余额重算', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (466, 0, 440, 'attendance:overtime-policy:read', '加班策略', 'MENU', '/attendance/overtime-policies', 'attendance/OvertimePolicyView', 'Timer', 12, 1, 'ACTIVE'),
    (467, 0, 466, 'attendance:overtime-policy:write', '加班策略维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (468, 0, 440, 'attendance:overtime-conversion:read', '加班转换', 'MENU', '/attendance/overtime-conversions', 'attendance/OvertimeConversionView', 'ArrowRightLeft', 13, 1, 'ACTIVE'),
    (469, 0, 468, 'attendance:overtime-conversion:decide', '转换拆分决定', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (470, 0, 440, 'attendance:notification:read', '站内通知', 'MENU', '/attendance/notifications', 'attendance/NotificationView', 'Bell', 14, 1, 'ACTIVE') ON CONFLICT DO NOTHING;

-- 授权（授权 ID 639+ 号段，接 V17 的 620..638；口径同 MySQL 版注释）
INSERT INTO bf_iam_role_permission (id, tenant_id, role_id, permission_id) VALUES
    (639, 0, 200, 457), (640, 0, 200, 458), (641, 0, 200, 459), (642, 0, 200, 460), (643, 0, 200, 461), (644, 0, 200, 462), (645, 0, 200, 463), (646, 0, 200, 464), (647, 0, 200, 465), (648, 0, 200, 466), (649, 0, 200, 467), (650, 0, 200, 468), (651, 0, 200, 469), (652, 0, 200, 470), (653, 0, 210, 457), (654, 0, 210, 458), (655, 0, 210, 459), (656, 0, 210, 461), (657, 0, 210, 462), (658, 0, 210, 464), (659, 0, 210, 466), (660, 0, 210, 467), (661, 0, 210, 468), (662, 0, 210, 469), (663, 0, 210, 470), (664, 0, 201, 457), (665, 0, 201, 458), (666, 0, 201, 461), (667, 0, 201, 464), (668, 0, 201, 466), (669, 0, 201, 468), (670, 0, 201, 469), (671, 0, 201, 470), (672, 0, 202, 457), (673, 0, 202, 458), (674, 0, 202, 461), (675, 0, 202, 464), (676, 0, 202, 466), (677, 0, 202, 468), (678, 0, 202, 470) ON CONFLICT DO NOTHING;
