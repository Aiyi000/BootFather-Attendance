-- V19 考勤插件阶段 2d：钉钉集成（同步台账/待办台账/消息台账 + 菜单权限种子）
-- 员工表钉钉字段（dingtalk_userid/unionid/mobile）2a 已建，核对够用，本版不补列。
-- 权限 ID 471+（接 V18 的 457..470），授权 ID 679+（接 639..678）。

CREATE TABLE IF NOT EXISTS bf_att_sync_run (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    start_date DATE DEFAULT NULL COMMENT '同步开始日期',
    end_date DATE DEFAULT NULL COMMENT '同步结束日期',
    dept_name VARCHAR(128) DEFAULT NULL COMMENT '限定部门（空=全部）',
    status VARCHAR(16) DEFAULT NULL COMMENT 'RUNNING/SUCCESS/FAILED',
    total_users INT NOT NULL DEFAULT 0,
    success_count INT NOT NULL DEFAULT 0,
    fail_count INT NOT NULL DEFAULT 0,
    new_records INT NOT NULL DEFAULT 0,
    updated_records INT NOT NULL DEFAULT 0,
    skipped_users INT NOT NULL DEFAULT 0,
    error_message TEXT COMMENT '失败原因（已回滚）',
    duration_ms BIGINT DEFAULT NULL,
    triggered_by VARCHAR(16) DEFAULT NULL COMMENT 'MANUAL/SCHEDULED',
    operator_id BIGINT DEFAULT NULL,
    operator_name VARCHAR(64) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted TINYINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    KEY idx_bf_att_sync_run_status (tenant_id, status, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '钉钉打卡同步台账';

CREATE TABLE IF NOT EXISTS bf_att_dingtalk_todo (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    approval_id BIGINT DEFAULT NULL,
    source_id VARCHAR(128) DEFAULT NULL COMMENT 'approval-<id>-<stepKey>，去重键',
    task_id VARCHAR(128) DEFAULT NULL COMMENT '钉钉待办 id（mock 时为 MOCK- 前缀）',
    executor_unionid VARCHAR(128) DEFAULT NULL,
    status VARCHAR(16) DEFAULT NULL COMMENT 'PENDING/DONE',
    due_time DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted TINYINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    KEY idx_bf_att_dt_todo_source (tenant_id, source_id),
    KEY idx_bf_att_dt_todo_approval (tenant_id, approval_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '钉钉待办台账';

CREATE TABLE IF NOT EXISTS bf_att_dingtalk_message_log (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    type VARCHAR(32) DEFAULT NULL COMMENT 'TODO_CREATE/TODO_COMPLETE/WORK_NOTICE',
    receiver VARCHAR(128) DEFAULT NULL COMMENT 'unionid 或 userid',
    title VARCHAR(255) DEFAULT NULL,
    status VARCHAR(16) DEFAULT NULL COMMENT 'SENT/MOCK/FAILED',
    task_id VARCHAR(128) DEFAULT NULL,
    detail TEXT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted TINYINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    KEY idx_bf_att_dt_msg_type (tenant_id, type, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '钉钉消息发送台账';

-- 菜单/权限（471 读=状态+同步记录，472 同步=人员/打卡手动同步，473 管理=请假同步/额度/透传）
INSERT IGNORE INTO bf_iam_permission (id, tenant_id, parent_id, perm_code, perm_name, perm_type, route_path, component_path, icon, sort_order, visible, status) VALUES
    (471, 0, 440, 'attendance:dingtalk:read', '钉钉同步', 'MENU', '/attendance/dingtalk-sync', 'attendance/DingTalkSyncView', 'RefreshCw', 15, 1, 'ACTIVE'),
    (472, 0, 471, 'attendance:dingtalk:sync', '手动同步', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (473, 0, 471, 'attendance:dingtalk:admin', '钉钉管理与透传', 'BUTTON', NULL, NULL, NULL, 2, 0, 'ACTIVE');

-- 授权：读/同步=超管(200)+人事(210)；管理=仅超管（透传统一超管，不带原透传缺校验的洞）
INSERT IGNORE INTO bf_iam_role_permission (id, tenant_id, role_id, permission_id) VALUES
    (679, 0, 200, 471), (680, 0, 200, 472), (681, 0, 200, 473),
    (682, 0, 210, 471), (683, 0, 210, 472);
