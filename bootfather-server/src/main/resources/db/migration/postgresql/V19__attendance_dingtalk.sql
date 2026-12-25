-- V19 考勤插件阶段 2d：钉钉集成（同步台账/待办台账/消息台账 + 菜单权限种子）
-- 员工表钉钉字段（dingtalk_userid/unionid/mobile）2a 已建，核对够用，本版不补列。
-- 权限 ID 471+（接 V18 的 457..470），授权 ID 679+（接 639..678）。

CREATE TABLE IF NOT EXISTS bf_att_sync_run (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    start_date DATE DEFAULT NULL,
    end_date DATE DEFAULT NULL,
    dept_name VARCHAR(128) DEFAULT NULL,
    status VARCHAR(16) DEFAULT NULL,
    total_users INT NOT NULL DEFAULT 0,
    success_count INT NOT NULL DEFAULT 0,
    fail_count INT NOT NULL DEFAULT 0,
    new_records INT NOT NULL DEFAULT 0,
    updated_records INT NOT NULL DEFAULT 0,
    skipped_users INT NOT NULL DEFAULT 0,
    error_message TEXT,
    duration_ms BIGINT DEFAULT NULL,
    triggered_by VARCHAR(16) DEFAULT NULL,
    operator_id BIGINT DEFAULT NULL,
    operator_name VARCHAR(64) DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_bf_att_sync_run_status ON bf_att_sync_run (tenant_id, status, id);

CREATE TABLE IF NOT EXISTS bf_att_dingtalk_todo (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    approval_id BIGINT DEFAULT NULL,
    source_id VARCHAR(128) DEFAULT NULL,
    task_id VARCHAR(128) DEFAULT NULL,
    executor_unionid VARCHAR(128) DEFAULT NULL,
    status VARCHAR(16) DEFAULT NULL,
    due_time TIMESTAMP DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_bf_att_dt_todo_source ON bf_att_dingtalk_todo (tenant_id, source_id);
CREATE INDEX IF NOT EXISTS idx_bf_att_dt_todo_approval ON bf_att_dingtalk_todo (tenant_id, approval_id, status);

CREATE TABLE IF NOT EXISTS bf_att_dingtalk_message_log (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    type VARCHAR(32) DEFAULT NULL,
    receiver VARCHAR(128) DEFAULT NULL,
    title VARCHAR(255) DEFAULT NULL,
    status VARCHAR(16) DEFAULT NULL,
    task_id VARCHAR(128) DEFAULT NULL,
    detail TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_bf_att_dt_msg_type ON bf_att_dingtalk_message_log (tenant_id, type, id);

INSERT INTO bf_iam_permission (id, tenant_id, parent_id, perm_code, perm_name, perm_type, route_path, component_path, icon, sort_order, visible, status) VALUES
    (471, 0, 440, 'attendance:dingtalk:read', '钉钉同步', 'MENU', '/attendance/dingtalk-sync', 'attendance/DingTalkSyncView', 'RefreshCw', 15, 1, 'ACTIVE'),
    (472, 0, 471, 'attendance:dingtalk:sync', '手动同步', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (473, 0, 471, 'attendance:dingtalk:admin', '钉钉管理与透传', 'BUTTON', NULL, NULL, NULL, 2, 0, 'ACTIVE')
ON CONFLICT (id) DO NOTHING;

INSERT INTO bf_iam_role_permission (id, tenant_id, role_id, permission_id) VALUES
    (679, 0, 200, 471), (680, 0, 200, 472), (681, 0, 200, 473),
    (682, 0, 210, 471), (683, 0, 210, 472)
ON CONFLICT (id) DO NOTHING;
