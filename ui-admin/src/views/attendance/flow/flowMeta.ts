import type { Component } from 'vue';
import {
  Bell,
  ClipboardCheck,
  CodeXml,
  CreditCard,
  Database,
  GitBranch,
  GitFork,
  Hand,
  Link,
  Mail,
  Repeat,
  Route,
  Send,
  Split,
  Workflow,
} from '@lucide/vue';
import type { FlowStep } from '@/types/attendance';

/**
 * 流程设计器共享常量与 Record<string, unknown> 窄化层。
 * 节点 kind / ruleType / 运算符等取值与原宜搭式设计器及后端 Flow*Dto 逐一对齐；
 * 文案只存 i18n 键（attendance.flows.*），由视图层 t() 渲染。
 */

export const FLOW_TYPES = ['LEAVE', 'OVERTIME', 'TRIP', 'MAKEUP'] as const;

export const BRANCH_KINDS = ['CONDITION', 'PARALLEL', 'INCLUSIVE', 'ROUTE'] as const;

export function isBranchKind(kind: string): boolean {
  return (BRANCH_KINDS as readonly string[]).includes(kind);
}

export interface KindMeta {
  icon: Component;
  /** 走 Element Plus 语义色变量，暗黑模式自动适配，不写死色值。 */
  color: string;
}

export const KIND_META: Record<string, KindMeta> = {
  APPROVER: { icon: ClipboardCheck, color: 'var(--el-color-primary)' },
  HANDLER: { icon: Hand, color: 'var(--el-color-primary)' },
  CC: { icon: Send, color: 'var(--el-color-success)' },
  CONDITION: { icon: GitBranch, color: 'var(--el-color-warning)' },
  PARALLEL: { icon: GitFork, color: 'var(--el-color-warning)' },
  INCLUSIVE: { icon: Split, color: 'var(--el-color-warning)' },
  ROUTE: { icon: Route, color: 'var(--el-color-danger)' },
  MESSAGE: { icon: Bell, color: 'var(--el-color-info)' },
  EMAIL: { icon: Mail, color: 'var(--el-color-info)' },
  CARD: { icon: CreditCard, color: 'var(--el-color-warning)' },
  DATA: { icon: Database, color: 'var(--el-color-success)' },
  SCRIPT: { icon: CodeXml, color: 'var(--bf-text-secondary)' },
  SUBFLOW: { icon: Workflow, color: 'var(--el-color-primary)' },
  CONNECTOR: { icon: Link, color: 'var(--bf-text-secondary)' },
};

export function kindMeta(kind: string): KindMeta {
  return KIND_META[kind] ?? { icon: Repeat, color: 'var(--bf-text-secondary)' };
}

export const RULE_TYPES = [
  'SPECIFIC_USER',
  'ROLE',
  'DEPT_MANAGER',
  'MULTI_LEVEL_MANAGER',
  'DIRECT_MANAGER',
  'DEPT_CONTACT',
  'SELF',
  'SELF_SELECT',
  'FORM_FIELD',
  'FROM_VARIABLE',
  'THIRD_PARTY',
  'ANY_ONE',
  'ALL',
] as const;

/** 角色选项与原设计器一致（后端按 ADMIN/HR/DEPT_MANAGER 解析）。 */
export const ROLE_VALUES = ['ADMIN', 'HR', 'DEPT_MANAGER'] as const;

/** 申请表单字段（字段权限用）。 */
export const FIELD_VALUES = [
  'durationHours',
  'reason',
  'subType',
  'startTime',
  'endTime',
  'makeupDate',
  'punchTime',
] as const;

/** 宜搭条件分支 12 种运算符。 */
export const CONDITION_OPS = [
  'gt',
  'ge',
  'lt',
  'le',
  'eq',
  'ne',
  'contains',
  'notContains',
  'hasValue',
  'noValue',
  'in',
  'notIn',
] as const;

export interface ConditionFieldDef {
  value: string;
  labelKey: string;
}

/** 各流程可用的条件字段（补卡也有逾期天数/小时数，保证四类流程都能加条件分支）。 */
export const CONDITION_FIELDS: Record<string, ConditionFieldDef[]> = {
  LEAVE: [
    { value: 'days', labelKey: 'attendance.flows.condField.leaveDays' },
    { value: 'hours', labelKey: 'attendance.flows.condField.leaveHours' },
    { value: 'subType', labelKey: 'attendance.flows.condField.leaveType' },
    { value: 'dept', labelKey: 'attendance.flows.condField.dept' },
  ],
  OVERTIME: [
    { value: 'hours', labelKey: 'attendance.flows.condField.overtimeHours' },
    { value: 'days', labelKey: 'attendance.flows.condField.overtimeDays' },
    { value: 'dept', labelKey: 'attendance.flows.condField.dept' },
  ],
  TRIP: [
    { value: 'days', labelKey: 'attendance.flows.condField.tripDays' },
    { value: 'hours', labelKey: 'attendance.flows.condField.tripHours' },
    { value: 'dept', labelKey: 'attendance.flows.condField.dept' },
  ],
  MAKEUP: [
    { value: 'days', labelKey: 'attendance.flows.condField.makeupDays' },
    { value: 'hours', labelKey: 'attendance.flows.condField.makeupHours' },
    { value: 'dept', labelKey: 'attendance.flows.condField.dept' },
  ],
};

/** 子类型兜底选项（请假优先用假期类型接口的 code/name，接口为空时用这里）。 */
export const SUB_TYPE_FALLBACK: Record<string, string[]> = {
  LEAVE: ['ANNUAL', 'SICK', 'PERSONAL', 'OTHER'],
  OVERTIME: ['WEEKDAY', 'WEEKEND', 'HOLIDAY'],
  TRIP: ['LOCAL', 'REMOTE'],
  MAKEUP: ['IN', 'OUT'],
};

export interface InsertItem {
  kind: string;
  labelKey: string;
  preset?: Record<string, string>;
}

export interface InsertGroup {
  labelKey: string;
  items: InsertItem[];
}

const kindItem = (kind: string): InsertItem => ({
  kind,
  labelKey: `attendance.flows.nodeKind.${kind}`,
});

/** 分组“+”菜单：顶层链可加全部；分支内只能加人工/消息/卡片/数据/脚本。 */
export const PLUS_GROUPS: InsertGroup[] = [
  {
    labelKey: 'attendance.flows.insertGroup.human',
    items: [
      kindItem('APPROVER'),
      { kind: 'HANDLER', labelKey: 'attendance.flows.insertItem.HANDLER_EXECUTOR' },
      kindItem('CC'),
    ],
  },
  {
    labelKey: 'attendance.flows.insertGroup.notify',
    items: [kindItem('MESSAGE'), kindItem('EMAIL')],
  },
  {
    labelKey: 'attendance.flows.insertGroup.branch',
    items: [kindItem('CONDITION'), kindItem('PARALLEL'), kindItem('INCLUSIVE'), kindItem('ROUTE'), kindItem('SUBFLOW')],
  },
  { labelKey: 'attendance.flows.insertGroup.connector', items: [kindItem('CONNECTOR')] },
  {
    labelKey: 'attendance.flows.insertGroup.data',
    items: ['CREATE', 'UPDATE', 'GET_ONE', 'GET_MANY', 'DELETE'].map((operation) => ({
      kind: 'DATA',
      labelKey: `attendance.flows.data.operationOpt.${operation}`,
      preset: { operation },
    })),
  },
  {
    labelKey: 'attendance.flows.insertGroup.card',
    items: ['SEND', 'UPDATE'].map((action) => ({
      kind: 'CARD',
      labelKey: `attendance.flows.insertItem.CARD_${action}`,
      preset: { action },
    })),
  },
  { labelKey: 'attendance.flows.insertGroup.developer', items: [kindItem('SCRIPT')] },
];

export const BRANCH_ALLOWED_KINDS = [
  'APPROVER',
  'HANDLER',
  'CC',
  'MESSAGE',
  'EMAIL',
  'CARD',
  'DATA',
  'SCRIPT',
] as const;

export const VERSION_STATES = ['DESIGN', 'ENABLED', 'DISABLED', 'HISTORY'] as const;

export function versionStateTagType(state: string): 'success' | 'warning' | 'danger' | 'info' {
  if (state === 'ENABLED') return 'success';
  if (state === 'DESIGN') return 'warning';
  if (state === 'DISABLED') return 'danger';
  return 'info';
}

/* ---------- 自动节点配置窄化（后端 DTO 字段形状，见 FlowMessageDto 等） ---------- */

export interface RecipientsCfg extends Record<string, unknown> {
  recipientsType: string;
  userIds: number[];
  role: string;
  field: string;
}

export interface MessageCfg extends RecipientsCfg {
  content: string;
  triggerStage: string;
}

export interface EmailCfg extends RecipientsCfg {
  subject: string;
  content: string;
}

export interface CardCfg extends Record<string, unknown> {
  group: string;
  title: string;
  content: string;
  action: string;
  cardId: number | null;
}

export interface DataCfg extends Record<string, unknown> {
  operation: string;
  recordId: number | null;
  fields: Record<string, string>;
  targetField: string;
}

export interface SubflowCfg extends Record<string, unknown> {
  targetFlowCode: string;
  fieldMapping: Record<string, string>;
  waitForChild: boolean;
  autoSubmit: boolean;
}

export interface ConnectorCfg extends Record<string, unknown> {
  service: string;
  config: Record<string, string>;
}

function strOf(v: unknown, fallback = ''): string {
  return typeof v === 'string' ? v : fallback;
}
function numOf(v: unknown): number | null {
  return typeof v === 'number' && Number.isFinite(v) ? v : null;
}
function boolOf(v: unknown, fallback: boolean): boolean {
  return typeof v === 'boolean' ? v : fallback;
}
function numArrayOf(v: unknown): number[] {
  return Array.isArray(v) ? v.filter((x): x is number => typeof x === 'number') : [];
}
function kvOf(v: unknown): Record<string, string> {
  if (!v || typeof v !== 'object' || Array.isArray(v)) return {};
  const out: Record<string, string> = {};
  for (const [k, val] of Object.entries(v as Record<string, unknown>)) {
    out[k] = typeof val === 'string' ? val : val == null ? '' : String(val);
  }
  return out;
}

/**
 * 把后端返回的 Record 配置原地补齐为已知形状（保留未知键，避免保存时丢字段），
 * 返回同一对象的类型化视图，面板 v-model 直接改它即改 step 上的配置。
 */
export function ensureMessageCfg(step: FlowStep): MessageCfg {
  const raw: Record<string, unknown> = step.message ?? {};
  const cfg = raw as MessageCfg;
  cfg.recipientsType = strOf(raw.recipientsType, 'ROLE');
  cfg.userIds = numArrayOf(raw.userIds);
  cfg.role = strOf(raw.role, 'HR');
  cfg.field = strOf(raw.field);
  cfg.content = strOf(raw.content);
  cfg.triggerStage = strOf(raw.triggerStage, 'NODE');
  step.message = cfg;
  return cfg;
}

export function ensureEmailCfg(step: FlowStep): EmailCfg {
  const raw: Record<string, unknown> = step.email ?? {};
  const cfg = raw as EmailCfg;
  cfg.recipientsType = strOf(raw.recipientsType, 'ROLE');
  cfg.userIds = numArrayOf(raw.userIds);
  cfg.role = strOf(raw.role, 'HR');
  cfg.field = strOf(raw.field);
  cfg.subject = strOf(raw.subject);
  cfg.content = strOf(raw.content);
  step.email = cfg;
  return cfg;
}

export function ensureCardCfg(step: FlowStep): CardCfg {
  const raw: Record<string, unknown> = step.card ?? {};
  const cfg = raw as CardCfg;
  cfg.group = strOf(raw.group);
  cfg.title = strOf(raw.title);
  cfg.content = strOf(raw.content);
  cfg.action = strOf(raw.action, 'SEND');
  cfg.cardId = numOf(raw.cardId);
  step.card = cfg;
  return cfg;
}

export function ensureDataCfg(step: FlowStep): DataCfg {
  const raw: Record<string, unknown> = step.data ?? {};
  const cfg = raw as DataCfg;
  cfg.operation = strOf(raw.operation, 'CREATE');
  cfg.recordId = numOf(raw.recordId);
  cfg.fields = kvOf(raw.fields);
  cfg.targetField = strOf(raw.targetField);
  step.data = cfg;
  return cfg;
}

export function ensureSubflowCfg(step: FlowStep): SubflowCfg {
  const raw: Record<string, unknown> = step.subflow ?? {};
  const cfg = raw as SubflowCfg;
  cfg.targetFlowCode = strOf(raw.targetFlowCode);
  cfg.fieldMapping = kvOf(raw.fieldMapping);
  cfg.waitForChild = boolOf(raw.waitForChild, true);
  cfg.autoSubmit = boolOf(raw.autoSubmit, true);
  step.subflow = cfg;
  return cfg;
}

export function ensureConnectorCfg(step: FlowStep): ConnectorCfg {
  const raw: Record<string, unknown> = step.connector ?? {};
  const cfg = raw as ConnectorCfg;
  cfg.service = strOf(raw.service);
  cfg.config = kvOf(raw.config);
  step.connector = cfg;
  return cfg;
}

/** 只读读取（节点摘要用），不改 step。 */
export function peekCfg(step: FlowStep): Record<string, unknown> {
  const raw =
    step.kind === 'MESSAGE'
      ? step.message
      : step.kind === 'EMAIL'
        ? step.email
        : step.kind === 'CARD'
          ? step.card
          : step.kind === 'DATA'
            ? step.data
            : step.kind === 'SUBFLOW'
              ? step.subflow
              : step.kind === 'CONNECTOR'
                ? step.connector
                : null;
  return raw ?? {};
}

export function cfgStr(cfg: Record<string, unknown>, key: string): string {
  return strOf(cfg[key]);
}
export function cfgNumArray(cfg: Record<string, unknown>, key: string): number[] {
  return numArrayOf(cfg[key]);
}
