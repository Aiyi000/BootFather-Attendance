-- BootFather 考勤插件 V16 — 主数据对齐 + 班次/考勤组/加班策略（PostgreSQL 17）
-- 主数据口径：部门/账号以平台 IAM 为准（bf_iam_department 部门树、bf_iam_user 账号、RBAC 角色）；
-- 考勤侧只建扩展表 bf_att_employee 挂考勤特有字段（钉钉标识、入职日期、考勤组、行顺序）。
-- 姓名在扩展表冗余存一份（name）：普通员工可未建平台账号，钉钉同步（阶段 2d）直接写扩展表，
-- 不必为了同步人员先建 IAM 账号；已关联账号时以扩展表姓名为考勤展示口径。
-- 与原考勤系统的差异：group_id 由字符串（grp-xxxx）改为考勤组雪花主键；班次适用部门由部门名改为 IAM 部门 id。

CREATE TABLE IF NOT EXISTS bf_att_employee (
    id               BIGINT       NOT NULL PRIMARY KEY,
    tenant_id        BIGINT       NOT NULL DEFAULT 0,
    iam_user_id      BIGINT                DEFAULT NULL,
    name             VARCHAR(64)  NOT NULL,
    dept_id          BIGINT                DEFAULT NULL,
    dingtalk_userid  VARCHAR(64)           DEFAULT NULL,
    dingtalk_unionid VARCHAR(64)           DEFAULT NULL,
    mobile           VARCHAR(32)           DEFAULT NULL,
    hire_date        DATE                  DEFAULT NULL,
    group_id         BIGINT                DEFAULT NULL,
    sort_order       INT          NOT NULL DEFAULT 0,
    status           VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by       VARCHAR(64)  NOT NULL DEFAULT 'system',
    updated_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by       VARCHAR(64)  NOT NULL DEFAULT 'system',
    deleted          SMALLINT      NOT NULL DEFAULT 0,
    version          INT          NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_shift (
    id              BIGINT        NOT NULL PRIMARY KEY,
    tenant_id       BIGINT        NOT NULL DEFAULT 0,
    name            VARCHAR(64)   NOT NULL,
    code            VARCHAR(32)   NOT NULL,
    start_time      TIME                   DEFAULT NULL,
    end_time        TIME                   DEFAULT NULL,
    work_hours      DOUBLE PRECISION        NOT NULL DEFAULT 0,
    overnight       SMALLINT       NOT NULL DEFAULT 0,
    rest_minutes    INT           NOT NULL DEFAULT 0,
    color           VARCHAR(16)   NOT NULL DEFAULT '#2563eb',
    enabled         SMALLINT       NOT NULL DEFAULT 1,
    all_departments SMALLINT       NOT NULL DEFAULT 1,
    remark          VARCHAR(512)           DEFAULT NULL,
    created_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      VARCHAR(64)   NOT NULL DEFAULT 'system',
    updated_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by      VARCHAR(64)   NOT NULL DEFAULT 'system',
    deleted         SMALLINT       NOT NULL DEFAULT 0,
    version         INT           NOT NULL DEFAULT 0
);

-- 多段班次的段用子表不用 JSON：与原考勤模型一致，每日核对/月报要按段判定，
-- 且双库（MySQL/PG）JSON 写法不同，子表最稳。
CREATE TABLE IF NOT EXISTS bf_att_shift_segment (
    id         BIGINT      NOT NULL PRIMARY KEY,
    tenant_id  BIGINT      NOT NULL DEFAULT 0,
    shift_id   BIGINT      NOT NULL,
    seq        INT         NOT NULL DEFAULT 0,
    start_time TIME                 DEFAULT NULL,
    end_time   TIME                 DEFAULT NULL,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted    SMALLINT     NOT NULL DEFAULT 0,
    version    INT         NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_shift_department (
    id         BIGINT      NOT NULL PRIMARY KEY,
    tenant_id  BIGINT      NOT NULL DEFAULT 0,
    shift_id   BIGINT      NOT NULL,
    dept_id    BIGINT      NOT NULL,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted    SMALLINT     NOT NULL DEFAULT 0,
    version    INT         NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_attendance_group (
    id         BIGINT       NOT NULL PRIMARY KEY,
    tenant_id  BIGINT       NOT NULL DEFAULT 0,
    name       VARCHAR(128) NOT NULL,
    dept_id    BIGINT                DEFAULT NULL,
    created_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64)  NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64)  NOT NULL DEFAULT 'system',
    deleted    SMALLINT      NOT NULL DEFAULT 0,
    version    INT          NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS bf_att_overtime_policy (
    id            BIGINT      NOT NULL PRIMARY KEY,
    tenant_id     BIGINT      NOT NULL DEFAULT 0,
    group_id      BIGINT      NOT NULL,
    convert_mode  VARCHAR(32) NOT NULL DEFAULT 'MANUAL',
    ratio_weekday DOUBLE PRECISION      NOT NULL DEFAULT 1,
    ratio_weekend DOUBLE PRECISION      NOT NULL DEFAULT 1,
    ratio_holiday DOUBLE PRECISION      NOT NULL DEFAULT 1,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by    VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by    VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted       SMALLINT     NOT NULL DEFAULT 0,
    version       INT         NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_bf_att_emp_dept ON bf_att_employee (tenant_id, dept_id);
CREATE INDEX IF NOT EXISTS idx_bf_att_emp_group ON bf_att_employee (tenant_id, group_id);
CREATE INDEX IF NOT EXISTS idx_bf_att_emp_iam_user ON bf_att_employee (tenant_id, iam_user_id);
CREATE INDEX IF NOT EXISTS idx_bf_att_emp_dingtalk ON bf_att_employee (tenant_id, dingtalk_userid);
CREATE INDEX IF NOT EXISTS idx_bf_att_shift_code ON bf_att_shift (tenant_id, code);
CREATE INDEX IF NOT EXISTS idx_bf_att_segment_shift ON bf_att_shift_segment (tenant_id, shift_id, seq);
CREATE INDEX IF NOT EXISTS idx_bf_att_shift_dept ON bf_att_shift_department (tenant_id, shift_id, dept_id);
CREATE INDEX IF NOT EXISTS idx_bf_att_group_name ON bf_att_attendance_group (tenant_id, name);
CREATE INDEX IF NOT EXISTS idx_bf_att_policy_group ON bf_att_overtime_policy (tenant_id, group_id);

-- 演示班次种子（业务种子 ID 9841+ 号段，接 V15 日历 9801..9834）：白班/夜班（跨夜）/半天班/普工班（两段）
INSERT INTO bf_att_shift (id, tenant_id, name, code, start_time, end_time, work_hours, overnight, rest_minutes, color) VALUES
    (9841, 0, '白班', 'DAY', '09:00:00', '18:00:00', 8, 0, 60, '#2563eb'),
    (9842, 0, '夜班', 'NIGHT', '20:00:00', '08:00:00', 11, 1, 60, '#7c3aed'),
    (9843, 0, '半天班', 'HALF', '09:00:00', '12:00:00', 3, 0, 0, '#059669'),
    (9844, 0, '普工班', 'GENERAL', '08:00:00', '18:00:00', 9, 0, 0, '#0891b2') ON CONFLICT DO NOTHING;
INSERT INTO bf_att_shift_segment (id, tenant_id, shift_id, seq, start_time, end_time) VALUES
    (9845, 0, 9844, 0, '08:00:00', '12:00:00'),
    (9846, 0, 9844, 1, '13:00:00', '18:00:00') ON CONFLICT DO NOTHING;

-- 菜单/权限（权限 ID 444+ 号段，接 V15 的 440..443）
INSERT INTO bf_iam_permission (
    id, tenant_id, parent_id, perm_code, perm_name, perm_type, route_path, component_path, icon, sort_order, visible, status
) VALUES
    (444, 0, 440, 'attendance:employee:read', '人员档案', 'MENU', '/attendance/employees', 'attendance/EmployeesView', 'Users', 2, 1, 'ACTIVE'),
    (445, 0, 444, 'attendance:employee:write', '人员档案维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (446, 0, 440, 'attendance:shift:read', '班次管理', 'MENU', '/attendance/shifts', 'attendance/ShiftsView', 'Clock', 3, 1, 'ACTIVE'),
    (447, 0, 446, 'attendance:shift:write', '班次维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (448, 0, 440, 'attendance:group:read', '考勤组管理', 'MENU', '/attendance/groups', 'attendance/AttendanceGroupsView', 'UsersRound', 4, 1, 'ACTIVE'),
    (449, 0, 448, 'attendance:group:write', '考勤组维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (450, 0, 448, 'attendance:group:delete', '考勤组删除', 'BUTTON', NULL, NULL, NULL, 2, 0, 'ACTIVE') ON CONFLICT DO NOTHING;

-- 授权（授权 ID 601+ 号段，接 V15 的 590..600）
-- 口径对齐原考勤系统：读全角色（行级范围由服务层过滤）；人员/班次/考勤组增改=超级管理员+人事
-- （班次删除原系统人事也可，故 shift:write 含删除）；考勤组删除仅超级管理员。
INSERT INTO bf_iam_role_permission (id, tenant_id, role_id, permission_id) VALUES
    (601, 0, 200, 444), (602, 0, 200, 445), (603, 0, 200, 446), (604, 0, 200, 447),
    (605, 0, 200, 448), (606, 0, 200, 449), (607, 0, 200, 450),
    (608, 0, 210, 444), (609, 0, 210, 445), (610, 0, 210, 446), (611, 0, 210, 447),
    (612, 0, 210, 448), (613, 0, 210, 449),
    (614, 0, 201, 444), (615, 0, 201, 446), (616, 0, 201, 448),
    (617, 0, 202, 444), (618, 0, 202, 446), (619, 0, 202, 448) ON CONFLICT DO NOTHING;
