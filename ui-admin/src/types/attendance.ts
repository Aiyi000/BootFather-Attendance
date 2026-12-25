/**
 * 考勤插件前端契约类型（阶段 3a：排班/班次/考勤组/员工/节假日历）。
 *
 * 字段严格对齐后端 bootfather-module-attendance 的 model/*View 与 *Command record：
 * LocalDate/LocalTime 以 ISO 字符串传输（yyyy-MM-dd / HH:mm:ss），id 为 number。
 */

/** 员工扩展档案视图（EmployeeView）。 */
export interface AttEmployee {
  id: number;
  iamUserId: number | null;
  name: string;
  deptId: number | null;
  deptName: string | null;
  dingtalkUserid: string | null;
  dingtalkUnionid: string | null;
  mobile: string | null;
  hireDate: string | null;
  groupId: number | null;
  groupName: string | null;
  sortOrder: number | null;
  status: string | null;
}

/** 员工档案保存命令（SaveEmployeeCommand，新建 id 为空）。 */
export interface SaveEmployeePayload {
  id?: number | null;
  iamUserId?: number | null;
  name: string;
  deptId?: number | null;
  dingtalkUserid?: string | null;
  dingtalkUnionid?: string | null;
  mobile?: string | null;
  hireDate?: string | null;
  groupId?: number | null;
  sortOrder?: number | null;
  status?: string | null;
}

/** 部门下拉选项（DepartmentOptionView，扁平表，前端自行拼树）。 */
export interface AttDepartmentOption {
  id: number;
  parentId: number;
  deptName: string;
  sortOrder: number | null;
}

/** 班次一段工作时间（ShiftView.SegmentView）。 */
export interface ShiftSegment {
  seq: number;
  startTime: string;
  endTime: string;
}

/** 班次视图（ShiftView）。 */
export interface AttShift {
  id: number;
  name: string;
  code: string;
  startTime: string | null;
  endTime: string | null;
  workHours: number | null;
  overnight: boolean | null;
  restMinutes: number | null;
  color: string | null;
  enabled: boolean | null;
  allDepartments: boolean | null;
  departmentIds: number[];
  segments: ShiftSegment[];
  remark: string | null;
}

/** 班次保存命令（SaveShiftCommand，工时/跨夜由服务端计算）。 */
export interface SaveShiftPayload {
  id?: number | null;
  name: string;
  code: string;
  startTime?: string | null;
  endTime?: string | null;
  restMinutes?: number | null;
  color?: string | null;
  enabled?: boolean | null;
  allDepartments?: boolean | null;
  departmentIds?: number[];
  segments?: Array<{ startTime: string; endTime: string }>;
  remark?: string | null;
}

/** 考勤组成员（GroupView.MemberView）。 */
export interface AttGroupMember {
  id: number;
  name: string;
  deptId: number | null;
  deptName: string | null;
}

/** 考勤组视图（GroupView，成员按当前用户数据范围过滤）。 */
export interface AttGroup {
  groupId: number;
  name: string;
  deptId: number | null;
  memberCount: number;
  members: AttGroupMember[];
  convertMode: string | null;
}

/** 考勤组下拉选项（GroupOptionView，groupId 为 null 表示未分组）。 */
export interface AttGroupOption {
  groupId: number | null;
  name: string;
  employeeCount: number;
}

/** 考勤组保存命令（SaveGroupCommand，编辑为改名+全量替换成员）。 */
export interface SaveGroupPayload {
  name: string;
  deptId?: number | null;
  memberIds: number[];
}

/** 节假日历例外日期（WorkCalendarDayView）。 */
export type WorkCalendarDayType = 'HOLIDAY' | 'ADJUSTED_WORKDAY' | 'COMPANY_HOLIDAY';

export interface WorkCalendarDay {
  id: number;
  calDate: string;
  dayType: WorkCalendarDayType | string;
  name: string;
  statutory: boolean;
  createdAt: string | null;
  updatedAt: string | null;
}

/** 节假日历保存命令（SaveWorkCalendarDayCommand）。 */
export interface SaveWorkCalendarDayPayload {
  id?: number | null;
  calDate: string;
  dayType: string;
  name: string;
  statutory?: boolean | null;
}

/** 月排班表员工行（MonthGridView.EmployeeRow）。 */
export interface MonthGridEmployee {
  id: number;
  name: string;
  deptId: number | null;
  deptName: string | null;
  groupId: number | null;
}

/** 月度排班表（MonthGridView，cells: employeeId -> 日期 -> shiftId）。 */
export interface MonthGrid {
  groupId: number | null;
  year: number;
  month: number;
  days: string[];
  employees: MonthGridEmployee[];
  shifts: AttShift[];
  cells: Record<string, Record<string, number>>;
}

/** 整月排班保存命令（SaveMonthGridCommand，groupId 为空=全部员工）。 */
export interface SaveMonthGridPayload {
  groupId: number | null;
  year: number;
  month: number;
  cells: Array<{ employeeId: number; date: string; shiftId: number | null }>;
}

/** 整月排班保存结果（SaveMonthGridResult）。 */
export interface SaveMonthGridResult {
  groupId: number | null;
  year: number;
  month: number;
  employees: number;
  schedules: number;
  changeCount: number;
  changes: Array<{
    employeeId: number;
    employeeName: string;
    deptName: string | null;
    date: string;
    oldShiftName: string | null;
    newShiftName: string | null;
  }>;
}
