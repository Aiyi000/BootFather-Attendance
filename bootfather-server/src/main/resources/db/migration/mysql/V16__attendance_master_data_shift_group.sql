-- BootFather 考勤插件 V16 — 主数据对齐 + 班次/考勤组/加班策略（MySQL 8.x）
-- 主数据口径：部门/账号以平台 IAM 为准（bf_iam_department 部门树、bf_iam_user 账号、RBAC 角色）；
-- 考勤侧只建扩展表 bf_att_employee 挂考勤特有字段（钉钉标识、入职日期、考勤组、行顺序）。
-- 姓名在扩展表冗余存一份（name）：普通员工可未建平台账号，钉钉同步（阶段 2d）直接写扩展表，
-- 不必为了同步人员先建 IAM 账号；已关联账号时以扩展表姓名为考勤展示口径。
-- 与原考勤系统的差异：group_id 由字符串（grp-xxxx）改为考勤组雪花主键；班次适用部门由部门名改为 IAM 部门 id。

CREATE TABLE IF NOT EXISTS bf_att_employee (
    id               BIGINT       NOT NULL PRIMARY KEY,
    tenant_id        BIGINT       NOT NULL DEFAULT 0,
    iam_user_id      BIGINT                DEFAULT NULL COMMENT '关联平台账号 bf_iam_user.id，未建号为 NULL',
    name             VARCHAR(64)  NOT NULL COMMENT '姓名（扩展表冗余，钉钉同步写此列）',
    dept_id          BIGINT                DEFAULT NULL COMMENT '所属部门 bf_iam_department.id',
    dingtalk_userid  VARCHAR(64)           DEFAULT NULL COMMENT '钉钉 userid',
    dingtalk_unionid VARCHAR(64)           DEFAULT NULL COMMENT '钉钉 unionid（免登/扫码交汇点）',
    mobile           VARCHAR(32)           DEFAULT NULL,
    hire_date        DATE                  DEFAULT NULL COMMENT '入职日期（年假计算）',
    group_id         BIGINT                DEFAULT NULL COMMENT '所属考勤组 bf_att_attendance_group.id，一人一组，NULL=未分组',
    sort_order       INT          NOT NULL DEFAULT 0 COMMENT '本部门内排班表行顺序',
    status           VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE 在职 / DISABLED 停用',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by       VARCHAR(64)  NOT NULL DEFAULT 'system',
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by       VARCHAR(64)  NOT NULL DEFAULT 'system',
    deleted          TINYINT      NOT NULL DEFAULT 0,
    version          INT          NOT NULL DEFAULT 0,
    KEY idx_bf_att_emp_dept (tenant_id, dept_id),
    KEY idx_bf_att_emp_group (tenant_id, group_id),
    KEY idx_bf_att_emp_iam_user (tenant_id, iam_user_id),
    KEY idx_bf_att_emp_dingtalk (tenant_id, dingtalk_userid)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '考勤员工扩展档案（关联 IAM 账号/部门）';

CREATE TABLE IF NOT EXISTS bf_att_shift (
    id              BIGINT        NOT NULL PRIMARY KEY,
    tenant_id       BIGINT        NOT NULL DEFAULT 0,
    name            VARCHAR(64)   NOT NULL COMMENT '班次名（白班/夜班/普工班）',
    code            VARCHAR(32)   NOT NULL COMMENT '班次编码，全局唯一（Service 校验）',
    start_time      TIME                   DEFAULT NULL COMMENT '上班时间（多段时为首段上班）',
    end_time        TIME                   DEFAULT NULL COMMENT '下班时间（多段时为末段下班，<=上班为跨夜）',
    work_hours      DOUBLE        NOT NULL DEFAULT 0 COMMENT '工作小时=各段时长之和-休息分钟，服务端计算',
    overnight       TINYINT       NOT NULL DEFAULT 0 COMMENT '是否跨夜',
    rest_minutes    INT           NOT NULL DEFAULT 0 COMMENT '段内另扣休息分钟',
    color           VARCHAR(16)   NOT NULL DEFAULT '#2563eb',
    enabled         TINYINT       NOT NULL DEFAULT 1 COMMENT '停用后排班不可选，已有排班不受影响',
    all_departments TINYINT       NOT NULL DEFAULT 1 COMMENT '1=全部部门可用，0=仅 bf_att_shift_department 里的部门',
    remark          VARCHAR(512)           DEFAULT NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      VARCHAR(64)   NOT NULL DEFAULT 'system',
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by      VARCHAR(64)   NOT NULL DEFAULT 'system',
    deleted         TINYINT       NOT NULL DEFAULT 0,
    version         INT           NOT NULL DEFAULT 0,
    KEY idx_bf_att_shift_code (tenant_id, code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '考勤班次';

-- 多段班次的段用子表不用 JSON：与原考勤模型一致，每日核对/月报要按段判定，
-- 且双库（MySQL/PG）JSON 写法不同，子表最稳。
CREATE TABLE IF NOT EXISTS bf_att_shift_segment (
    id         BIGINT      NOT NULL PRIMARY KEY,
    tenant_id  BIGINT      NOT NULL DEFAULT 0,
    shift_id   BIGINT      NOT NULL,
    seq        INT         NOT NULL DEFAULT 0 COMMENT '段序号，从 0 起按时间先后',
    start_time TIME                 DEFAULT NULL,
    end_time   TIME                 DEFAULT NULL COMMENT '<=start_time 表示该段跨夜（只能是最后一段）',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted    TINYINT     NOT NULL DEFAULT 0,
    version    INT         NOT NULL DEFAULT 0,
    KEY idx_bf_att_segment_shift (tenant_id, shift_id, seq)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '班次工作时段（多段班次）';

CREATE TABLE IF NOT EXISTS bf_att_shift_department (
    id         BIGINT      NOT NULL PRIMARY KEY,
    tenant_id  BIGINT      NOT NULL DEFAULT 0,
    shift_id   BIGINT      NOT NULL,
    dept_id    BIGINT      NOT NULL COMMENT 'IAM 部门 id（原系统存部门名，迁移后改 id）',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted    TINYINT     NOT NULL DEFAULT 0,
    version    INT         NOT NULL DEFAULT 0,
    KEY idx_bf_att_shift_dept (tenant_id, shift_id, dept_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '班次适用部门（all_departments=0 时才有行）';

CREATE TABLE IF NOT EXISTS bf_att_attendance_group (
    id         BIGINT       NOT NULL PRIMARY KEY,
    tenant_id  BIGINT       NOT NULL DEFAULT 0,
    name       VARCHAR(128) NOT NULL COMMENT '考勤组名（唯一，Service 校验）',
    dept_id    BIGINT                DEFAULT NULL COMMENT '建组来源部门（整部门建组时记，纯备注口径）',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64)  NOT NULL DEFAULT 'system',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by VARCHAR(64)  NOT NULL DEFAULT 'system',
    deleted    TINYINT      NOT NULL DEFAULT 0,
    version    INT          NOT NULL DEFAULT 0,
    KEY idx_bf_att_group_name (tenant_id, name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '自定义考勤组';

CREATE TABLE IF NOT EXISTS bf_att_overtime_policy (
    id            BIGINT      NOT NULL PRIMARY KEY,
    tenant_id     BIGINT      NOT NULL DEFAULT 0,
    group_id      BIGINT      NOT NULL COMMENT '考勤组 id，一组一条',
    convert_mode  VARCHAR(32) NOT NULL DEFAULT 'MANUAL' COMMENT 'AUTO_COMP_OFF/AUTO_WORK_HOURS/MANUAL',
    ratio_weekday DOUBLE      NOT NULL DEFAULT 1,
    ratio_weekend DOUBLE      NOT NULL DEFAULT 1,
    ratio_holiday DOUBLE      NOT NULL DEFAULT 1,
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by    VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by    VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted       TINYINT     NOT NULL DEFAULT 0,
    version       INT         NOT NULL DEFAULT 0,
    KEY idx_bf_att_policy_group (tenant_id, group_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '考勤组级加班转换策略';

-- 演示班次种子（业务种子 ID 9841+ 号段，接 V15 日历 9801..9834）：白班/夜班（跨夜）/半天班/普工班（两段）
INSERT IGNORE INTO bf_att_shift (id, tenant_id, name, code, start_time, end_time, work_hours, overnight, rest_minutes, color) VALUES
    (9841, 0, '白班', 'DAY', '09:00:00', '18:00:00', 8, 0, 60, '#2563eb'),
    (9842, 0, '夜班', 'NIGHT', '20:00:00', '08:00:00', 11, 1, 60, '#7c3aed'),
    (9843, 0, '半天班', 'HALF', '09:00:00', '12:00:00', 3, 0, 0, '#059669'),
    (9844, 0, '普工班', 'GENERAL', '08:00:00', '18:00:00', 9, 0, 0, '#0891b2');
INSERT IGNORE INTO bf_att_shift_segment (id, tenant_id, shift_id, seq, start_time, end_time) VALUES
    (9845, 0, 9844, 0, '08:00:00', '12:00:00'),
    (9846, 0, 9844, 1, '13:00:00', '18:00:00');

-- 菜单/权限（权限 ID 444+ 号段，接 V15 的 440..443）
INSERT IGNORE INTO bf_iam_permission (
    id, tenant_id, parent_id, perm_code, perm_name, perm_type, route_path, component_path, icon, sort_order, visible, status
) VALUES
    (444, 0, 440, 'attendance:employee:read', '人员档案', 'MENU', '/attendance/employees', 'attendance/EmployeesView', 'Users', 2, 1, 'ACTIVE'),
    (445, 0, 444, 'attendance:employee:write', '人员档案维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (446, 0, 440, 'attendance:shift:read', '班次管理', 'MENU', '/attendance/shifts', 'attendance/ShiftsView', 'Clock', 3, 1, 'ACTIVE'),
    (447, 0, 446, 'attendance:shift:write', '班次维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (448, 0, 440, 'attendance:group:read', '考勤组管理', 'MENU', '/attendance/groups', 'attendance/AttendanceGroupsView', 'UsersRound', 4, 1, 'ACTIVE'),
    (449, 0, 448, 'attendance:group:write', '考勤组维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (450, 0, 448, 'attendance:group:delete', '考勤组删除', 'BUTTON', NULL, NULL, NULL, 2, 0, 'ACTIVE');

-- 授权（授权 ID 601+ 号段，接 V15 的 590..600）
-- 口径对齐原考勤系统：读全角色（行级范围由服务层过滤）；人员/班次/考勤组增改=超级管理员+人事
-- （班次删除原系统人事也可，故 shift:write 含删除）；考勤组删除仅超级管理员。
INSERT IGNORE INTO bf_iam_role_permission (id, tenant_id, role_id, permission_id) VALUES
    (601, 0, 200, 444), (602, 0, 200, 445), (603, 0, 200, 446), (604, 0, 200, 447),
    (605, 0, 200, 448), (606, 0, 200, 449), (607, 0, 200, 450),
    (608, 0, 210, 444), (609, 0, 210, 445), (610, 0, 210, 446), (611, 0, 210, 447),
    (612, 0, 210, 448), (613, 0, 210, 449),
    (614, 0, 201, 444), (615, 0, 201, 446), (616, 0, 201, 448),
    (617, 0, 202, 444), (618, 0, 202, 446), (619, 0, 202, 448);
