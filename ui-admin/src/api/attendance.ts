import { http } from '@/utils/http';
import type {
  AttDepartmentOption,
  AttEmployee,
  AttGroup,
  AttGroupOption,
  AttShift,
  MonthGrid,
  SaveEmployeePayload,
  SaveGroupPayload,
  SaveMonthGridPayload,
  SaveMonthGridResult,
  SaveShiftPayload,
  SaveWorkCalendarDayPayload,
  WorkCalendarDay,
} from '@/types/attendance';

/**
 * 考勤插件接口封装（对应后端 `/api/v1/plugins/attendance/**`，http 基址已含 /api/v1）。
 * 阶段 3a 覆盖：员工档案 / 班次 / 考勤组 / 月排班 / 节假日历。
 */
const BASE = '/plugins/attendance';

export const attendanceApi = {
  // 员工档案（attendance:employee:read/write）
  listEmployees(): Promise<AttEmployee[]> {
    return http.get<AttEmployee[]>(`${BASE}/employees`);
  },
  listDepartmentOptions(): Promise<AttDepartmentOption[]> {
    return http.get<AttDepartmentOption[]>(`${BASE}/employees/departments`);
  },
  createEmployee(payload: SaveEmployeePayload): Promise<AttEmployee> {
    return http.post<AttEmployee>(`${BASE}/employees`, payload);
  },
  updateEmployee(id: number, payload: SaveEmployeePayload): Promise<AttEmployee> {
    return http.put<AttEmployee>(`${BASE}/employees/${id}`, payload);
  },

  // 班次（attendance:shift:read/write，删除也在 write 内：人事可删，与原系统一致）
  listShifts(): Promise<AttShift[]> {
    return http.get<AttShift[]>(`${BASE}/shifts`);
  },
  listEnabledShifts(deptId?: number): Promise<AttShift[]> {
    return http.get<AttShift[]>(`${BASE}/shifts/enabled`, {
      params: deptId !== undefined ? { deptId } : undefined,
    });
  },
  createShift(payload: SaveShiftPayload): Promise<AttShift> {
    return http.post<AttShift>(`${BASE}/shifts`, payload);
  },
  updateShift(id: number, payload: SaveShiftPayload): Promise<AttShift> {
    return http.put<AttShift>(`${BASE}/shifts/${id}`, payload);
  },
  deleteShift(id: number): Promise<void> {
    return http.delete<void>(`${BASE}/shifts/${id}`);
  },

  // 考勤组（attendance:group:read/write/delete，删除仅超级管理员）
  listGroups(): Promise<AttGroup[]> {
    return http.get<AttGroup[]>(`${BASE}/groups`);
  },
  listGroupOptions(): Promise<AttGroupOption[]> {
    return http.get<AttGroupOption[]>(`${BASE}/groups/options`);
  },
  createGroup(payload: SaveGroupPayload): Promise<AttGroup> {
    return http.post<AttGroup>(`${BASE}/groups`, payload);
  },
  updateGroup(groupId: number, payload: SaveGroupPayload): Promise<AttGroup> {
    return http.put<AttGroup>(`${BASE}/groups/${groupId}`, payload);
  },
  deleteGroup(groupId: number): Promise<Record<string, unknown>> {
    return http.delete<Record<string, unknown>>(`${BASE}/groups/${groupId}`);
  },

  // 月排班（attendance:schedule:read/write，人事无 write 故只读）
  getMonthGrid(groupId: number | null, year: number, month: number): Promise<MonthGrid> {
    return http.get<MonthGrid>(`${BASE}/schedules/grid`, {
      params: { ...(groupId !== null ? { groupId } : {}), year, month },
    });
  },
  saveMonthGrid(payload: SaveMonthGridPayload): Promise<SaveMonthGridResult> {
    return http.post<SaveMonthGridResult>(`${BASE}/schedules/grid`, payload);
  },
  reorderEmployees(deptId: number, employeeIds: number[]): Promise<void> {
    return http.put<void>(`${BASE}/schedules/order`, { deptId, employeeIds });
  },

  // 节假日历（attendance:calendar:read/write/delete，删除仅超级管理员）
  getWorkCalendarMonth(year: number, month: number): Promise<Record<string, WorkCalendarDay>> {
    return http.get<Record<string, WorkCalendarDay>>(`${BASE}/work-calendar`, {
      params: { year, month },
    });
  },
  listWorkCalendarYear(year: number): Promise<WorkCalendarDay[]> {
    return http.get<WorkCalendarDay[]>(`${BASE}/work-calendar/year`, { params: { year } });
  },
  createWorkCalendarDay(payload: SaveWorkCalendarDayPayload): Promise<WorkCalendarDay> {
    return http.post<WorkCalendarDay>(`${BASE}/work-calendar`, payload);
  },
  updateWorkCalendarDay(id: number, payload: SaveWorkCalendarDayPayload): Promise<WorkCalendarDay> {
    return http.put<WorkCalendarDay>(`${BASE}/work-calendar/${id}`, payload);
  },
  deleteWorkCalendarDay(id: number): Promise<void> {
    return http.delete<void>(`${BASE}/work-calendar/${id}`);
  },
};
