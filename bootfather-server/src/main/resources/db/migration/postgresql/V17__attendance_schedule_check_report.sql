-- BootFather 考勤插件 V17 — 排班/打卡/每日核对/加班转换占位（PostgreSQL 17）
-- 表结构对齐原考勤系统 schedules / attendance_records / daily_check_results：
-- 一员工一天一行（唯一性由 Service 校验，逻辑删除表不用物理唯一键，同 V15/V16 口径）。
-- 排班行存班次名/起止/工时快照；核对逐段判定读班次现行段定义、工时读排班快照（原口径）。

CREATE TABLE IF NOT EXISTS bf_att_schedule (
    id              BIGINT      NOT NULL PRIMARY KEY,
    tenant_id       BIGINT      NOT NULL DEFAULT 0,
    employee_id     BIGINT      NOT NULL,
    work_date       DATE        NOT NULL,
    shift_id        BIGINT               DEFAULT NULL,
    shift_name      VARCHAR(64)          DEFAULT NULL,
    start_time      TIME                 DEFAULT NULL,
    end_time        TIME                 DEFAULT NULL,
    scheduled_hours DOUBLE PRECISION      NOT NULL DEFAULT 0,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by      VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted         SMALLINT     NOT NULL DEFAULT 0,
    version         INT         NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_bf_att_sched_emp_date ON bf_att_schedule (tenant_id, employee_id, work_date);
CREATE INDEX IF NOT EXISTS idx_bf_att_sched_date ON bf_att_schedule (tenant_id, work_date);
CREATE INDEX IF NOT EXISTS idx_bf_att_sched_shift ON bf_att_schedule (tenant_id, shift_id);

CREATE TABLE IF NOT EXISTS bf_att_punch_record (
    id                  BIGINT       NOT NULL PRIMARY KEY,
    tenant_id           BIGINT       NOT NULL DEFAULT 0,
    employee_id         BIGINT       NOT NULL,
    work_date           DATE         NOT NULL,
    check_in            TIME                  DEFAULT NULL,
    check_out           TIME                  DEFAULT NULL,
    work_hours          DOUBLE PRECISION       NOT NULL DEFAULT 0,
    source              VARCHAR(32)  NOT NULL DEFAULT 'MANUAL',
    punches_json        TEXT                  DEFAULT NULL,
    time_result         VARCHAR(32)           DEFAULT NULL,
    location_result     VARCHAR(32)           DEFAULT NULL,
    is_legal            VARCHAR(8)            DEFAULT NULL,
    invalid_record_type VARCHAR(64)           DEFAULT NULL,
    invalid_record_msg  VARCHAR(512)          DEFAULT NULL,
    source_type         VARCHAR(32)           DEFAULT NULL,
    device_id           VARCHAR(64)           DEFAULT NULL,
    dingtalk_class_id   BIGINT                DEFAULT NULL,
    dingtalk_group_id   BIGINT                DEFAULT NULL,
    dingtalk_plan_id    BIGINT                DEFAULT NULL,
    raw_json            TEXT                  DEFAULT NULL,
    created_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by          VARCHAR(64)  NOT NULL DEFAULT 'system',
    updated_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          VARCHAR(64)  NOT NULL DEFAULT 'system',
    deleted             SMALLINT      NOT NULL DEFAULT 0,
    version             INT          NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_bf_att_punch_emp_date ON bf_att_punch_record (tenant_id, employee_id, work_date);
CREATE INDEX IF NOT EXISTS idx_bf_att_punch_date ON bf_att_punch_record (tenant_id, work_date);

CREATE TABLE IF NOT EXISTS bf_att_daily_check (
    id                   BIGINT       NOT NULL PRIMARY KEY,
    tenant_id            BIGINT       NOT NULL DEFAULT 0,
    employee_id          BIGINT       NOT NULL,
    work_date            DATE         NOT NULL,
    status               VARCHAR(32)           DEFAULT NULL,
    reason               VARCHAR(512)          DEFAULT NULL,
    scheduled_hours      DOUBLE PRECISION       NOT NULL DEFAULT 0,
    actual_hours         DOUBLE PRECISION       NOT NULL DEFAULT 0,
    segment_details_json TEXT                  DEFAULT NULL,
    created_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by           VARCHAR(64)  NOT NULL DEFAULT 'system',
    updated_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by           VARCHAR(64)  NOT NULL DEFAULT 'system',
    deleted              SMALLINT      NOT NULL DEFAULT 0,
    version              INT          NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_bf_att_check_emp_date ON bf_att_daily_check (tenant_id, employee_id, work_date);
CREATE INDEX IF NOT EXISTS idx_bf_att_check_date ON bf_att_daily_check (tenant_id, work_date);

-- 加班转换占位表：审批阶段（2c）接转换决策链，本阶段月报「加班转工时」列读此表（无数据为 0）
CREATE TABLE IF NOT EXISTS bf_att_overtime_conversion (
    id             BIGINT      NOT NULL PRIMARY KEY,
    tenant_id      BIGINT      NOT NULL DEFAULT 0,
    employee_id    BIGINT      NOT NULL,
    approval_id    BIGINT               DEFAULT NULL,
    work_date      DATE                 DEFAULT NULL,
    sub_type       VARCHAR(32)          DEFAULT NULL,
    overtime_hours DOUBLE PRECISION      NOT NULL DEFAULT 0,
    ratio          DOUBLE PRECISION      NOT NULL DEFAULT 1,
    comp_off_hours DOUBLE PRECISION      NOT NULL DEFAULT 0,
    work_hours     DOUBLE PRECISION      NOT NULL DEFAULT 0,
    status         VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by     VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by     VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted        SMALLINT     NOT NULL DEFAULT 0,
    version        INT         NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_bf_att_conv_emp_date ON bf_att_overtime_conversion (tenant_id, employee_id, work_date);

-- 菜单/权限（权限 ID 451+ 号段，接 V16 的 444..450）
INSERT INTO bf_iam_permission (
    id, tenant_id, parent_id, perm_code, perm_name, perm_type, route_path, component_path, icon, sort_order, visible, status
) VALUES
    (451, 0, 440, 'attendance:schedule:read', '月度排班', 'MENU', '/attendance/scheduling', 'attendance/SchedulingView', 'CalendarDays', 5, 1, 'ACTIVE'),
    (452, 0, 451, 'attendance:schedule:write', '排班维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (453, 0, 440, 'attendance:check:read', '每日核对', 'MENU', '/attendance/daily-check', 'attendance/DailyCheckView', 'ClipboardCheck', 6, 1, 'ACTIVE'),
    (454, 0, 453, 'attendance:check:run', '手动核对', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (455, 0, 453, 'attendance:punch:write', '打卡录入', 'BUTTON', NULL, NULL, NULL, 2, 0, 'ACTIVE'),
    (456, 0, 440, 'attendance:report:read', '月度报表', 'MENU', '/attendance/monthly-report', 'attendance/MonthlyReportView', 'ChartColumn', 7, 1, 'ACTIVE') ON CONFLICT DO NOTHING;

-- 授权（授权 ID 620+ 号段，接 V16 的 601..619）
-- 口径对齐原考勤系统：排班写=超级管理员+部门负责人（人事不可改排班，故 HR 不授 schedule:write；
-- 人事兼任负责人时服务层再按角色拦截）；月报普通员工不可看（不授 STAFF）；核对读/手动核对全角色（范围过滤）。
INSERT INTO bf_iam_role_permission (id, tenant_id, role_id, permission_id) VALUES
    (620, 0, 200, 451), (621, 0, 200, 452), (622, 0, 200, 453), (623, 0, 200, 454),
    (624, 0, 200, 455), (625, 0, 200, 456),
    (626, 0, 210, 451), (627, 0, 210, 453), (628, 0, 210, 454), (629, 0, 210, 455),
    (630, 0, 210, 456),
    (631, 0, 201, 451), (632, 0, 201, 452), (633, 0, 201, 453), (634, 0, 201, 454),
    (635, 0, 201, 456),
    (636, 0, 202, 451), (637, 0, 202, 453), (638, 0, 202, 454) ON CONFLICT DO NOTHING;
