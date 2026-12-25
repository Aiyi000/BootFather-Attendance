-- BootFather 考勤插件 V15 — 节假日历（PostgreSQL 17）
-- 迁移自独立排班考勤系统 work_calendar：只存例外日期，普通工作日/周末靠星期推导。
-- 种子为 2027 年官方放假调休安排 34 条（13 个法定日本日），与原系统 schema.sql 一致。

CREATE TABLE IF NOT EXISTS bf_att_work_calendar (
    id         BIGINT       NOT NULL PRIMARY KEY,
    tenant_id  BIGINT       NOT NULL DEFAULT 0,
    cal_date   DATE         NOT NULL,
    day_type   VARCHAR(32)  NOT NULL,
    name       VARCHAR(64)  NOT NULL,
    statutory  SMALLINT     NOT NULL DEFAULT 0,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64)  NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64)  NOT NULL DEFAULT 'system',
    deleted    SMALLINT     NOT NULL DEFAULT 0,
    version    INT          NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_bf_att_calendar_date ON bf_att_work_calendar (tenant_id, cal_date);

-- 2027 年种子（业务种子 ID 9800+ 号段）；唯一性由 Service 层校验（逻辑删除表不用物理唯一键，见 V14 经验）
INSERT INTO bf_att_work_calendar (id, tenant_id, cal_date, day_type, name, statutory) VALUES
    (9801, 0, DATE '2027-01-01', 'HOLIDAY', '元旦', 1),
    (9802, 0, DATE '2027-01-02', 'HOLIDAY', '元旦', 0),
    (9803, 0, DATE '2027-01-03', 'HOLIDAY', '元旦', 0),
    (9804, 0, DATE '2027-01-31', 'ADJUSTED_WORKDAY', '调休上班', 0),
    (9805, 0, DATE '2027-02-05', 'HOLIDAY', '春节', 1),
    (9806, 0, DATE '2027-02-06', 'HOLIDAY', '春节', 1),
    (9807, 0, DATE '2027-02-07', 'HOLIDAY', '春节', 1),
    (9808, 0, DATE '2027-02-08', 'HOLIDAY', '春节', 1),
    (9809, 0, DATE '2027-02-09', 'HOLIDAY', '春节', 0),
    (9810, 0, DATE '2027-02-10', 'HOLIDAY', '春节', 0),
    (9811, 0, DATE '2027-02-11', 'HOLIDAY', '春节', 0),
    (9812, 0, DATE '2027-02-12', 'HOLIDAY', '春节', 0),
    (9813, 0, DATE '2027-02-13', 'HOLIDAY', '春节', 0),
    (9814, 0, DATE '2027-02-14', 'ADJUSTED_WORKDAY', '调休上班', 0),
    (9815, 0, DATE '2027-04-03', 'HOLIDAY', '清明节', 0),
    (9816, 0, DATE '2027-04-04', 'HOLIDAY', '清明节', 0),
    (9817, 0, DATE '2027-04-05', 'HOLIDAY', '清明节', 1),
    (9818, 0, DATE '2027-05-01', 'HOLIDAY', '劳动节', 1),
    (9819, 0, DATE '2027-05-02', 'HOLIDAY', '劳动节', 1),
    (9820, 0, DATE '2027-05-03', 'HOLIDAY', '劳动节', 0),
    (9821, 0, DATE '2027-05-04', 'HOLIDAY', '劳动节', 0),
    (9822, 0, DATE '2027-05-05', 'HOLIDAY', '劳动节', 0),
    (9823, 0, DATE '2027-05-08', 'ADJUSTED_WORKDAY', '调休上班', 0),
    (9824, 0, DATE '2027-06-09', 'HOLIDAY', '端午节', 1),
    (9825, 0, DATE '2027-09-15', 'HOLIDAY', '中秋节', 1),
    (9826, 0, DATE '2027-09-26', 'ADJUSTED_WORKDAY', '调休上班', 0),
    (9827, 0, DATE '2027-10-01', 'HOLIDAY', '国庆节', 1),
    (9828, 0, DATE '2027-10-02', 'HOLIDAY', '国庆节', 1),
    (9829, 0, DATE '2027-10-03', 'HOLIDAY', '国庆节', 1),
    (9830, 0, DATE '2027-10-04', 'HOLIDAY', '国庆节', 0),
    (9831, 0, DATE '2027-10-05', 'HOLIDAY', '国庆节', 0),
    (9832, 0, DATE '2027-10-06', 'HOLIDAY', '国庆节', 0),
    (9833, 0, DATE '2027-10-07', 'HOLIDAY', '国庆节', 0),
    (9834, 0, DATE '2027-10-09', 'ADJUSTED_WORKDAY', '调休上班', 0)
ON CONFLICT DO NOTHING;

-- 考勤菜单目录 + 节假日历菜单/按钮权限（权限 ID 440+ 号段）
INSERT INTO bf_iam_permission (
    id, tenant_id, parent_id, perm_code, perm_name, perm_type, route_path, component_path, icon, sort_order, visible, status
) VALUES
    (440, 0, 0, 'attendance:root', '考勤管理', 'DIRECTORY', '/attendance', NULL, 'CalendarDays', 60, 1, 'ACTIVE'),
    (441, 0, 440, 'attendance:calendar:read', '节假日历', 'MENU', '/attendance/work-calendar', 'attendance/WorkCalendarView', 'CalendarDays', 1, 1, 'ACTIVE'),
    (442, 0, 441, 'attendance:calendar:write', '节假日历维护', 'BUTTON', NULL, NULL, NULL, 1, 0, 'ACTIVE'),
    (443, 0, 441, 'attendance:calendar:delete', '节假日历删除', 'BUTTON', NULL, NULL, NULL, 2, 0, 'ACTIVE')
ON CONFLICT DO NOTHING;

-- 人事角色（对齐原考勤系统 HR：全部数据可看、维护类可增改、删除仅管理员；角色 ID 210+ 号段）
INSERT INTO bf_iam_role (id, tenant_id, role_code, role_name, data_scope, status, description)
VALUES (210, 0, 'HR', '人事', 'ALL', 'ACTIVE', '考勤人事：全部考勤数据可看，班次/假期类型/考勤组/节假日历可增改（删除仅超级管理员）')
ON CONFLICT DO NOTHING;

-- 授权（授权 ID 590+ 号段）：读全角色；增改超级管理员+人事；删除仅超级管理员
INSERT INTO bf_iam_role_permission (id, tenant_id, role_id, permission_id) VALUES
    (590, 0, 200, 440), (591, 0, 200, 441), (592, 0, 200, 442), (593, 0, 200, 443),
    (594, 0, 210, 440), (595, 0, 210, 441), (596, 0, 210, 442),
    (597, 0, 201, 440), (598, 0, 201, 441),
    (599, 0, 202, 440), (600, 0, 202, 441)
ON CONFLICT DO NOTHING;
