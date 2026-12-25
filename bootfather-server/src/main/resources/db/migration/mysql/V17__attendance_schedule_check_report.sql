-- BootFather 考勤插件 V17 — 排班/打卡/每日核对/加班转换占位（MySQL 8.x）
-- 表结构对齐原考勤系统 schedules / attendance_records / daily_check_results：
-- 一员工一天一行（唯一性由 Service 校验，逻辑删除表不用物理唯一键，同 V15/V16 口径）。
-- 排班行存班次名/起止/工时快照；核对逐段判定读班次现行段定义、工时读排班快照（原口径）。

CREATE TABLE IF NOT EXISTS bf_att_schedule (
    id              BIGINT      NOT NULL PRIMARY KEY,
    tenant_id       BIGINT      NOT NULL DEFAULT 0,
    employee_id     BIGINT      NOT NULL COMMENT 'bf_att_employee.id',
    work_date       DATE        NOT NULL COMMENT '排班日期',
    shift_id        BIGINT               DEFAULT NULL COMMENT 'bf_att_shift.id，手工排班可空',
    shift_name      VARCHAR(64)          DEFAULT NULL COMMENT '班次名快照',
    start_time      TIME                 DEFAULT NULL COMMENT '上班时间快照（多段为首段）',
    end_time        TIME                 DEFAULT NULL COMMENT '下班时间快照（多段为末段，<=上班为跨夜）',
    scheduled_hours DOUBLE      NOT NULL DEFAULT 0 COMMENT '排班工时快照（保存时取班次 workHours）',
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by      VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted         TINYINT     NOT NULL DEFAULT 0,
    version         INT         NOT NULL DEFAULT 0,
    KEY idx_bf_att_sched_emp_date (tenant_id, employee_id, work_date),
    KEY idx_bf_att_sched_date (tenant_id, work_date),
    KEY idx_bf_att_sched_shift (tenant_id, shift_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '排班（一员工一天一行）';

CREATE TABLE IF NOT EXISTS bf_att_punch_record (
    id                  BIGINT       NOT NULL PRIMARY KEY,
    tenant_id           BIGINT       NOT NULL DEFAULT 0,
    employee_id         BIGINT       NOT NULL,
    work_date           DATE         NOT NULL,
    check_in            TIME                  DEFAULT NULL COMMENT '首卡时刻冗余（punches 首项）',
    check_out           TIME                  DEFAULT NULL COMMENT '末卡时刻冗余（跨夜为次日凌晨时刻）',
    work_hours          DOUBLE       NOT NULL DEFAULT 0 COMMENT '打卡侧配对工时（与核对逐段工时两套口径）',
    source              VARCHAR(32)  NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/MOCK/DINGTALK/MAKEUP',
    punches_json        TEXT                  DEFAULT NULL COMMENT '当天全部打卡时刻 JSON 数组，核对真正输入',
    time_result         VARCHAR(32)           DEFAULT NULL COMMENT '钉钉回填时间结果',
    location_result     VARCHAR(32)           DEFAULT NULL COMMENT '钉钉回填位置结果',
    is_legal            VARCHAR(8)            DEFAULT NULL COMMENT '钉钉 Y/N',
    invalid_record_type VARCHAR(64)           DEFAULT NULL,
    invalid_record_msg  VARCHAR(512)          DEFAULT NULL,
    source_type         VARCHAR(32)           DEFAULT NULL COMMENT '钉钉打卡来源类型',
    device_id           VARCHAR(64)           DEFAULT NULL,
    dingtalk_class_id   BIGINT                DEFAULT NULL,
    dingtalk_group_id   BIGINT                DEFAULT NULL,
    dingtalk_plan_id    BIGINT                DEFAULT NULL,
    raw_json            TEXT                  DEFAULT NULL COMMENT '钉钉原始记录 JSON（同步阶段写）',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by          VARCHAR(64)  NOT NULL DEFAULT 'system',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by          VARCHAR(64)  NOT NULL DEFAULT 'system',
    deleted             TINYINT      NOT NULL DEFAULT 0,
    version             INT          NOT NULL DEFAULT 0,
    KEY idx_bf_att_punch_emp_date (tenant_id, employee_id, work_date),
    KEY idx_bf_att_punch_date (tenant_id, work_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '打卡记录（一员工一天一行）';

CREATE TABLE IF NOT EXISTS bf_att_daily_check (
    id                   BIGINT       NOT NULL PRIMARY KEY,
    tenant_id            BIGINT       NOT NULL DEFAULT 0,
    employee_id          BIGINT       NOT NULL,
    work_date            DATE         NOT NULL,
    status               VARCHAR(32)           DEFAULT NULL COMMENT 'NORMAL/ABNORMAL',
    reason               VARCHAR(512)          DEFAULT NULL,
    scheduled_hours      DOUBLE       NOT NULL DEFAULT 0 COMMENT '核对时从排班拷贝',
    actual_hours         DOUBLE       NOT NULL DEFAULT 0 COMMENT '逐段工时之和，请假/缺勤为 0',
    segment_details_json TEXT                  DEFAULT NULL COMMENT '各段判定明细 JSON 数组',
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by           VARCHAR(64)  NOT NULL DEFAULT 'system',
    updated_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by           VARCHAR(64)  NOT NULL DEFAULT 'system',
    deleted              TINYINT      NOT NULL DEFAULT 0,
    version              INT          NOT NULL DEFAULT 0,
    KEY idx_bf_att_check_emp_date (tenant_id, employee_id, work_date),
    KEY idx_bf_att_check_date (tenant_id, work_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '每日核对结果（一员工一天一行）';

-- 加班转换占位表：审批阶段（2c）接转换决策链，本阶段月报「加班转工时」列读此表（无数据为 0）
CREATE TABLE IF NOT EXISTS bf_att_overtime_conversion (
    id             BIGINT      NOT NULL PRIMARY KEY,
    tenant_id      BIGINT      NOT NULL DEFAULT 0,
    employee_id    BIGINT      NOT NULL,
    approval_id    BIGINT               DEFAULT NULL COMMENT '加班审批单 id（2c 接）',
    work_date      DATE                 DEFAULT NULL COMMENT '加班日期（月报归属月）',
    sub_type       VARCHAR(32)          DEFAULT NULL COMMENT 'WEEKDAY/WEEKEND/HOLIDAY',
    overtime_hours DOUBLE      NOT NULL DEFAULT 0,
    ratio          DOUBLE      NOT NULL DEFAULT 1,
    comp_off_hours DOUBLE      NOT NULL DEFAULT 0 COMMENT '转调休小时',
    work_hours     DOUBLE      NOT NULL DEFAULT 0 COMMENT '转工时小时（月报列）',
    status         VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/DECIDED',
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by     VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by     VARCHAR(64) NOT NULL DEFAULT 'system',
    deleted        TINYINT     NOT NULL DEFAULT 0,
    version        INT         NOT NULL DEFAULT 0,
    KEY idx_bf_att_conv_emp_date (tenant_id, employee_id, work_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '加班转换记录（占位，2c 接决策链）';

-- 菜单/权限（权限 ID 451+ 号段，接 V16 的 444..450）
INSERT IGNORE INTO bf_iam_permission (
    id, tenant_id, parent_id, perm_code, perm_name, perm_type, route_path, component_path, icon, sort_order, visible, status
) VALUES
    (451, 0, 440, 'attendance:schedule:read', '月度排班', 'MENU', '/attendance/scheduling', 'attendance/SchedulingView', 'CalendarDays', 5, 1, 'ACTIVE'),
    (452, 0, 451, 'attendance:schedule:write', '排班维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (453, 0, 440, 'attendance:check:read', '每日核对', 'MENU', '/attendance/daily-check', 'attendance/DailyCheckView', 'ClipboardCheck', 6, 1, 'ACTIVE'),
    (454, 0, 453, 'attendance:check:run', '手动核对', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (455, 0, 453, 'attendance:punch:write', '打卡录入', 'BUTTON', NULL, NULL, NULL, 2, 0, 'ACTIVE'),
    (456, 0, 440, 'attendance:report:read', '月度报表', 'MENU', '/attendance/monthly-report', 'attendance/MonthlyReportView', 'ChartColumn', 7, 1, 'ACTIVE');

-- 授权（授权 ID 620+ 号段，接 V16 的 601..619）
-- 口径对齐原考勤系统：排班写=超级管理员+部门负责人（人事不可改排班，故 HR 不授 schedule:write；
-- 人事兼任负责人时服务层再按角色拦截）；月报普通员工不可看（不授 STAFF）；核对读/手动核对全角色（范围过滤）。
INSERT IGNORE INTO bf_iam_role_permission (id, tenant_id, role_id, permission_id) VALUES
    (620, 0, 200, 451), (621, 0, 200, 452), (622, 0, 200, 453), (623, 0, 200, 454),
    (624, 0, 200, 455), (625, 0, 200, 456),
    (626, 0, 210, 451), (627, 0, 210, 453), (628, 0, 210, 454), (629, 0, 210, 455),
    (630, 0, 210, 456),
    (631, 0, 201, 451), (632, 0, 201, 452), (633, 0, 201, 453), (634, 0, 201, 454),
    (635, 0, 201, 456),
    (636, 0, 202, 451), (637, 0, 202, 453), (638, 0, 202, 454);
