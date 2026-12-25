<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { ElMessage, ElMessageBox } from 'element-plus';
import {
  ChevronDown,
  ChevronRight,
  CircleCheck,
  Crosshair,
  Eye,
  FileClock,
  Maximize2,
  Minimize2,
  Minus,
  Pencil,
  Play,
  Plus,
  Power,
  RefreshCw,
  Rocket,
  Save,
  Settings2,
  UserRound,
  Workflow,
  X,
} from '@lucide/vue';
import { attendanceApi } from '@/api/attendance';
import { useAuthStore } from '@/stores/auth';
import type {
  AttEmployee,
  FlowBranch,
  FlowConditionGroup,
  FlowDefinition,
  FlowStep,
  FlowVersion,
  LeaveType,
} from '@/types/attendance';
import FlowConditionEditor from './flow/FlowConditionEditor.vue';
import FlowFieldPermissions from './flow/FlowFieldPermissions.vue';
import FlowInsertControl from './flow/FlowInsertControl.vue';
import FlowKvEditor from './flow/FlowKvEditor.vue';
import FlowNodeActions from './flow/FlowNodeActions.vue';
import {
  BRANCH_ALLOWED_KINDS,
  CONDITION_FIELDS,
  FIELD_VALUES,
  PLUS_GROUPS,
  ROLE_VALUES,
  RULE_TYPES,
  SUB_TYPE_FALLBACK,
  cfgNumArray,
  cfgStr,
  ensureCardCfg,
  ensureConnectorCfg,
  ensureDataCfg,
  ensureEmailCfg,
  ensureMessageCfg,
  ensureSubflowCfg,
  isBranchKind,
  kindMeta,
  peekCfg,
  versionStateTagType,
  type CardCfg,
  type ConnectorCfg,
  type DataCfg,
  type EmailCfg,
  type InsertGroup,
  type InsertItem,
  type MessageCfg,
  type RecipientsCfg,
  type SubflowCfg,
} from './flow/flowMeta';

defineOptions({ name: 'FlowDesignerView' });

const { t } = useI18n();
const authStore = useAuthStore();
/** 人事只读：无 attendance:flow:write 时隐藏/禁用全部写操作（后端写接口也仅超管）。 */
const canWrite = computed(
  () => authStore.isPlatformSuperAdmin || authStore.hasPermission('attendance:flow:write'),
);
const readOnly = computed(() => !canWrite.value);
function guardEdit(): boolean {
  if (readOnly.value) {
    ElMessage.warning(t('attendance.flows.msg.readonlyWarn'));
    return true;
  }
  return false;
}

/* ---------- 列表与设计器状态 ---------- */
const mode = ref<'list' | 'designer'>('list');
const flows = ref<FlowDefinition[]>([]);
const listLoading = ref(false);
const flow = ref<FlowDefinition | null>(null);
const users = ref<AttEmployee[]>([]);
const leaveTypes = ref<LeaveType[]>([]);
const saving = ref(false);
const dirty = ref(false);

type Selection =
  | { target: 'initiator' }
  | { target: 'step'; step: FlowStep }
  | { target: 'branch'; step: FlowStep; branch: FlowBranch }
  | { target: 'node'; step: FlowStep; branch: FlowBranch; node: FlowStep };
const sel = ref<Selection | null>(null);
const plusAt = ref<{ list: FlowStep[]; index: number } | null>(null);
const openSection = ref<string | null>('flowSettings');
const flowSettingsButton = ref<HTMLButtonElement | null>(null);

const AUTO_APPROVAL_KEYS = ['mergeInitiator', 'mergeAdjacent', 'dedupe'] as const;
const OVERTIME_CONVERT_MODES = ['FOLLOW', 'AUTO_COMP_OFF', 'AUTO_WORK_HOURS', 'MANUAL'] as const;
const ZOOM_OPTIONS = [50, 75, 100, 125, 160] as const;
const zoom = ref<number>(100);
const expanded = ref(false);
const expandButton = ref<HTMLButtonElement | null>(null);
const canvasViewport = ref<HTMLElement | null>(null);
const settingsHeading = ref<HTMLElement | null>(null);
const dragState = ref<{ list: FlowStep[]; index: number } | null>(null);

let seq = 0;
function nid(): string {
  seq += 1;
  return `n${seq}_${Date.now().toString(36)}`;
}
function markDirty(): void {
  if (readOnly.value) return;
  dirty.value = true;
}
function errText(e: unknown): string {
  return e instanceof Error ? e.message : String(e);
}

/* ---------- 选项与展示文本 ---------- */
const flowType = computed<string>(() => {
  const f = flow.value;
  if (f?.type) return f.type;
  const code = f?.flowCode ?? '';
  if (code.startsWith('overtime')) return 'OVERTIME';
  if (code.startsWith('trip')) return 'TRIP';
  if (code.startsWith('makeup')) return 'MAKEUP';
  return 'LEAVE';
});
const isOvertimeFlow = computed(() => flowType.value === 'OVERTIME');

/** 选人选项：员工档案中已关联平台账号者（流程 userIds 存平台用户 id）。 */
const userOptions = computed(() =>
  users.value
    .filter((u) => u.iamUserId != null)
    .map((u) => ({
      value: u.iamUserId as number,
      label: u.deptName ? `${u.name}（${u.deptName}）` : u.name,
      name: u.name,
    })),
);
function userNames(ids: number[] | null | undefined): string {
  return (ids ?? [])
    .map((id) => userOptions.value.find((u) => u.value === id)?.name ?? `#${id}`)
    .join('、');
}
function roleLabel(role: string | null | undefined): string {
  return role ? t(`attendance.flows.role.${role}`) : '';
}
function kindLabel(kind: string): string {
  return t(`attendance.flows.nodeKind.${kind}`);
}
const conditionFieldOptions = computed(() =>
  (CONDITION_FIELDS[flowType.value] ?? []).map((f) => ({ value: f.value, label: t(f.labelKey) })),
);
const subTypeOptionsFor = computed<Array<{ value: string; label: string }>>(() => {
  if (flowType.value === 'LEAVE' && leaveTypes.value.length) {
    return leaveTypes.value.map((lt) => ({ value: lt.code, label: lt.name }));
  }
  return (SUB_TYPE_FALLBACK[flowType.value] ?? []).map((v) => ({
    value: v,
    label: t(`attendance.flows.subType.${v}`),
  }));
});
const defaultField = computed(() => conditionFieldOptions.value[0]?.value ?? 'days');
function fieldLabel(field: string): string {
  return conditionFieldOptions.value.find((x) => x.value === field)?.label ?? field;
}
function opLabel(op: string): string {
  return t(`attendance.flows.op.${op}`);
}
function dataOpLabel(op: string): string {
  return op ? t(`attendance.flows.data.operationOpt.${op}`) : t('attendance.flows.nodeSub.notSet');
}
function multiModeShort(m: string | null | undefined): string {
  return m ? t(`attendance.flows.multiModeShort.${m}`) : '';
}
function approvalTypeLabel(a: string | null | undefined): string {
  return a ? t(`attendance.flows.approvalType.${a}`) : '';
}
/** 子流程目标：流程列表中除当前流程外（含假期子类型流程）。 */
const subflowTargetOptions = computed(() =>
  flows.value
    .filter((f) => f.flowCode !== flow.value?.flowCode)
    .map((f) => ({ value: f.flowCode, label: f.flowName || f.flowCode })),
);
function subflowLabel(code: string): string {
  return flows.value.find((f) => f.flowCode === code)?.flowName || code;
}
function parseCsv(v: string): string[] {
  return v
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
}
function fieldPermLabel(p: { field: string; permission: string }): string {
  const field = (FIELD_VALUES as readonly string[]).includes(p.field)
    ? t(`attendance.flows.fieldPerm.field.${p.field}`)
    : p.field;
  return t('attendance.flows.fieldPermText', {
    field,
    permission: t(`attendance.flows.fieldPerm.permission.${p.permission}`),
  });
}

/* ---------- 版本状态 ---------- */
function versionStateOf(row: {
  versionState: string | null;
  isPublish: number | null;
  activityStatus: number | null;
}): string {
  if (row.versionState) return row.versionState;
  if (row.isPublish === 1) return row.activityStatus === 0 ? 'DISABLED' : 'ENABLED';
  if (row.isPublish === 9) return 'HISTORY';
  return 'DESIGN';
}
const flowVersionState = computed(() => (flow.value ? versionStateOf(flow.value) : 'DESIGN'));
const initiatorSub = computed(() => {
  const c = flow.value?.initiatorConfig;
  if (!c) return t('attendance.flows.initiatorSubAll');
  if (c.submitScope === 'ROLE') {
    return t('attendance.flows.initiatorSubRole', {
      roles: (c.submitRoles ?? []).map(roleLabel).join('、'),
    });
  }
  if (c.submitScope === 'USER') {
    return t('attendance.flows.initiatorSubUser', {
      names: userNames(c.submitUserIds) || t('attendance.flows.nodeSub.notSelected'),
    });
  }
  return t('attendance.flows.initiatorSubAll');
});

/* ---------- 节点计数（开始 1 + 结束 1 + 任务/自动/抄送 1 + 条件/路由 1 + 并行/包容 2） ---------- */
function countSteps(steps: FlowStep[] | null | undefined): number {
  let n = 0;
  for (const s of steps ?? []) {
    if (isBranchKind(s.kind)) {
      n += s.kind === 'PARALLEL' || s.kind === 'INCLUSIVE' ? 2 : 1;
      for (const b of s.branches ?? []) n += countSteps(b.nodes);
    } else {
      n += 1;
    }
  }
  return n;
}
const totalNodeCount = computed(() => (flow.value ? 2 + countSteps(flow.value.steps) : 0));
const nearNodeLimit = computed(() => totalNodeCount.value > 80 && totalNodeCount.value <= 100);
function countSubflows(steps: FlowStep[] | null | undefined): number {
  let n = 0;
  for (const s of steps ?? []) {
    if (s.kind === 'SUBFLOW') n += 1;
    for (const b of s.branches ?? []) n += countSubflows(b.nodes);
  }
  return n;
}

/* ---------- 规范化：补客户端 id、子配置默认值、路由目标还原 ---------- */
function blankStep(kind: string, name: string): FlowStep {
  return {
    id: nid(),
    nodeCode: null,
    kind,
    name,
    groupKey: null,
    ruleType: null,
    role: null,
    userIds: [],
    multiMode: null,
    ratioValue: null,
    countValue: null,
    deptLevel: null,
    deptLevelSkipSame: null,
    variableName: null,
    formField: null,
    approvalType: null,
    emptyHandler: null,
    allowEmptySubmit: null,
    conditionMode: null,
    conditionApprovers: null,
    fieldPermissions: null,
    buttons: null,
    rejectConfig: null,
    advanced: null,
    ccStage: null,
    message: null,
    email: null,
    card: null,
    data: null,
    script: null,
    subflow: null,
    connector: null,
    branches: null,
  };
}

function normalizeGroups(groups: FlowConditionGroup[] | null | undefined): void {
  for (const g of groups ?? []) {
    g.conditions = g.conditions ?? [];
    g.groups = g.groups ?? [];
    normalizeGroups(g.groups);
  }
}

function ensureStepDefaults(s: FlowStep): void {
  s.userIds = s.userIds ?? [];
  if (s.kind === 'APPROVER' || s.kind === 'HANDLER') {
    s.conditionApprovers = s.conditionApprovers ?? [];
    s.fieldPermissions = s.fieldPermissions ?? [];
    s.buttons = s.buttons ?? {
      approveOpinionRequired: null,
      rejectOpinionRequired: null,
      allowDraft: null,
      allowTransfer: null,
      allowAddSign: null,
      addSignCap: null,
    };
    s.rejectConfig = s.rejectConfig ?? { allowResubmit: null, rollbackNodeCode: null };
    s.advanced = s.advanced ?? {
      allowTransfer: null,
      allowAddSign: null,
      addSignCap: null,
      allowReturn: null,
      allowComment: null,
      allowRecall: null,
      timeout: null,
    };
    s.advanced.timeout = s.advanced.timeout ?? {
      enabled: false,
      duration: 3,
      unit: 'NATURAL_DAY',
      action: 'REMIND',
      remindCount: 3,
      remindIntervalMinutes: 60,
      jumpNodeCode: '',
    };
    s.conditionMode = s.conditionMode ?? 'FIXED';
    s.multiMode = s.multiMode ?? 'ANY';
    s.approvalType = s.approvalType ?? 'MANUAL';
    s.emptyHandler = s.emptyHandler ?? 'SKIP';
    for (const ca of s.conditionApprovers) {
      ca.groups = ca.groups ?? [];
      if (!ca.step) {
        ca.step = blankStep('APPROVER', '');
        ca.step.ruleType = 'DEPT_MANAGER';
        ca.step.multiMode = 'ANY';
      }
      ca.step.userIds = ca.step.userIds ?? [];
      ca.step.multiMode = ca.step.multiMode ?? 'ANY';
      normalizeGroups(ca.groups);
    }
  }
  if (s.kind === 'CC') s.ccStage = s.ccStage ?? 'NODE';
  if (s.kind === 'MESSAGE') ensureMessageCfg(s);
  if (s.kind === 'EMAIL') ensureEmailCfg(s);
  if (s.kind === 'CARD') ensureCardCfg(s);
  if (s.kind === 'DATA') ensureDataCfg(s);
  if (s.kind === 'SCRIPT') {
    s.script = s.script ?? { script: '', inputs: [], outputs: [] };
    s.script.inputs = s.script.inputs ?? [];
    s.script.outputs = s.script.outputs ?? [];
  }
  if (s.kind === 'SUBFLOW') ensureSubflowCfg(s);
  if (s.kind === 'CONNECTOR') ensureConnectorCfg(s);
}

function normalize(dto: FlowDefinition): FlowDefinition {
  dto.steps = dto.steps ?? [];
  dto.initiatorConfig = dto.initiatorConfig ?? {
    submitScope: 'ALL',
    submitRoles: [],
    submitUserIds: [],
    fieldPermissions: [],
  };
  dto.initiatorConfig.fieldPermissions = dto.initiatorConfig.fieldPermissions ?? [];
  dto.initiatorConfig.submitRoles = dto.initiatorConfig.submitRoles ?? [];
  dto.initiatorConfig.submitUserIds = dto.initiatorConfig.submitUserIds ?? [];
  dto.initiatorConfig.submitScope = dto.initiatorConfig.submitScope ?? 'ALL';
  dto.autoApproval = dto.autoApproval ?? {
    mergeInitiator: false,
    mergeAdjacent: false,
    dedupe: false,
  };
  if (!dto.overtimeConvertMode) dto.overtimeConvertMode = 'FOLLOW';
  const walk = (steps: FlowStep[]): void => {
    for (const s of steps) {
      s.id = s.id ?? nid();
      ensureStepDefaults(s);
      for (const b of s.branches ?? []) {
        b.id = b.id ?? nid();
        b.groups = b.groups ?? [];
        b.nodes = b.nodes ?? [];
        normalizeGroups(b.groups);
        walk(b.nodes);
      }
    }
  };
  walk(dto.steps);
  // 路由分支按 targetNodeCode 还原 targetStepId（保存时后端再按 targetStepId 重建）
  const resolveRoutes = (steps: FlowStep[]): void => {
    for (const s of steps) {
      if (s.kind === 'ROUTE') {
        for (const b of s.branches ?? []) {
          if (!b.targetStepId && b.targetNodeCode) {
            const target = dto.steps.find((x) => x.nodeCode === b.targetNodeCode);
            if (target) b.targetStepId = target.id;
          }
        }
      }
      for (const b of s.branches ?? []) resolveRoutes(b.nodes ?? []);
    }
  };
  resolveRoutes(dto.steps);
  return dto;
}

/* ---------- 加载 ---------- */
async function loadFlows(): Promise<void> {
  listLoading.value = true;
  try {
    flows.value = await attendanceApi.listFlows();
  } catch (e) {
    ElMessage.error(t('attendance.loadFailed', { message: errText(e) }));
  } finally {
    listLoading.value = false;
  }
}

async function confirmDiscard(): Promise<boolean> {
  if (!dirty.value) return true;
  try {
    await ElMessageBox.confirm(
      t('attendance.flows.msg.switchConfirm'),
      t('attendance.flows.msg.switchConfirmTitle'),
      { type: 'warning' },
    );
    return true;
  } catch {
    return false;
  }
}

/** 编辑某流程：有草稿编辑草稿，否则编辑已发布版（保存时后端生成新草稿）。 */
async function openDesigner(row: FlowDefinition): Promise<void> {
  if (!(await confirmDiscard())) return;
  try {
    const dto = await attendanceApi.getFlow(row.flowCode);
    const edit =
      dto.hasDraft && dto.draftDefinitionId
        ? await attendanceApi.getFlowById(dto.draftDefinitionId)
        : dto;
    flow.value = normalize(edit);
    dirty.value = false;
    sel.value = null;
    plusAt.value = null;
    mode.value = 'designer';
  } catch (e) {
    ElMessage.error(t('attendance.flows.msg.loadFlowFailed', { message: errText(e) }));
  }
}

async function openDesignerById(definitionId: number): Promise<void> {
  if (!(await confirmDiscard())) return;
  try {
    flow.value = normalize(await attendanceApi.getFlowById(definitionId));
    dirty.value = false;
    sel.value = null;
    plusAt.value = null;
    versionsVisible.value = false;
    mode.value = 'designer';
  } catch (e) {
    ElMessage.error(t('attendance.flows.msg.loadFlowFailed', { message: errText(e) }));
  }
}

async function backToList(): Promise<void> {
  if (!(await confirmDiscard())) return;
  dirty.value = false;
  expanded.value = false;
  mode.value = 'list';
  await loadFlows();
}

async function loadAux(): Promise<void> {
  const [userRes, leaveRes] = await Promise.allSettled([
    attendanceApi.listEmployees(),
    attendanceApi.listLeaveTypes(),
  ]);
  if (userRes.status === 'fulfilled') users.value = userRes.value;
  else ElMessage.error(t('attendance.flows.msg.loadUsersFailed', { message: errText(userRes.reason) }));
  if (leaveRes.status === 'fulfilled') leaveTypes.value = leaveRes.value;
}

/* ---------- 选中与面板 ---------- */
function selectInitiator(): void {
  sel.value = { target: 'initiator' };
  plusAt.value = null;
}
function selectStep(step: FlowStep): void {
  sel.value = { target: 'step', step };
  plusAt.value = null;
}
function selectBranch(step: FlowStep, branch: FlowBranch): void {
  sel.value = { target: 'branch', step, branch };
  plusAt.value = null;
}
function selectBranchNode(step: FlowStep, branch: FlowBranch, node: FlowStep): void {
  sel.value = { target: 'node', step, branch, node };
  plusAt.value = null;
}
const isSelectedStep = (step: FlowStep): boolean =>
  sel.value?.target === 'step' && sel.value.step === step;
const isSelectedBranch = (step: FlowStep, branch: FlowBranch): boolean =>
  sel.value?.target === 'branch' && sel.value.step === step && sel.value.branch === branch;
const isSelectedBranchNode = (step: FlowStep, branch: FlowBranch, node: FlowStep): boolean =>
  sel.value?.target === 'node' &&
  sel.value.step === step &&
  sel.value.branch === branch &&
  sel.value.node === node;

/** 右侧面板正在编辑的审批/办理/抄送/自动节点（顶层步骤或分支内节点）。 */
const panelNode = computed<FlowStep | null>(() => {
  if (!sel.value) return null;
  if (sel.value.target === 'step' && !isBranchKind(sel.value.step.kind)) return sel.value.step;
  if (sel.value.target === 'node') return sel.value.node;
  return null;
});
const panelBranchStep = computed<FlowStep | null>(() =>
  sel.value?.target === 'step' && isBranchKind(sel.value.step.kind) ? sel.value.step : null,
);
const panelBranch = computed<{ step: FlowStep; branch: FlowBranch } | null>(() =>
  sel.value?.target === 'branch' ? { step: sel.value.step, branch: sel.value.branch } : null,
);

/** 自动节点配置的类型化视图（normalize 已补齐形状，这里取同一对象引用供 v-model）。 */
const panelMessage = computed<MessageCfg | null>(() =>
  panelNode.value?.kind === 'MESSAGE' ? ensureMessageCfg(panelNode.value) : null,
);
const panelEmail = computed<EmailCfg | null>(() =>
  panelNode.value?.kind === 'EMAIL' ? ensureEmailCfg(panelNode.value) : null,
);
const panelRecipients = computed<RecipientsCfg | null>(() => panelMessage.value ?? panelEmail.value);
const panelCard = computed<CardCfg | null>(() =>
  panelNode.value?.kind === 'CARD' ? ensureCardCfg(panelNode.value) : null,
);
const panelData = computed<DataCfg | null>(() =>
  panelNode.value?.kind === 'DATA' ? ensureDataCfg(panelNode.value) : null,
);
const panelSubflow = computed<SubflowCfg | null>(() =>
  panelNode.value?.kind === 'SUBFLOW' ? ensureSubflowCfg(panelNode.value) : null,
);
const panelConnector = computed<ConnectorCfg | null>(() =>
  panelNode.value?.kind === 'CONNECTOR' ? ensureConnectorCfg(panelNode.value) : null,
);

function toggleSection(id: string): void {
  openSection.value = openSection.value === id ? null : id;
}
async function showFlowSettings(): Promise<void> {
  sel.value = null;
  await nextTick();
  flowSettingsButton.value?.focus();
}
function defaultSectionFor(s: Selection | null): string {
  if (!s) return 'flowSettings';
  if (s.target === 'initiator') return 'initiator';
  if (s.target === 'branch') {
    return ['CONDITION', 'INCLUSIVE', 'ROUTE'].includes(s.step.kind) ? 'conditions' : 'basic';
  }
  return 'basic';
}
watch(sel, (s) => {
  openSection.value = defaultSectionFor(s);
});

/* ---------- 画布工具：缩放 / 全屏 / 拖拽排序 ---------- */
function changeZoom(direction: number): void {
  const idx = ZOOM_OPTIONS.indexOf(zoom.value as (typeof ZOOM_OPTIONS)[number]);
  const next = ZOOM_OPTIONS[idx + direction];
  if (next) zoom.value = next;
}
function backToStart(): void {
  canvasViewport.value?.scrollTo({ top: 0, left: 0 });
}
function focusSettings(): void {
  settingsHeading.value?.focus();
}
function focusCanvas(): void {
  expandButton.value?.focus();
}
async function setExpanded(value: boolean): Promise<void> {
  expanded.value = value;
  await nextTick();
  expandButton.value?.focus({ preventScroll: true });
}
function onWorkspaceEscape(event: KeyboardEvent): void {
  if (event.defaultPrevented) return;
  const target = event.target as HTMLElement | null;
  if (target?.closest('input, textarea, [role="combobox"]')) return;
  if (plusAt.value) {
    const trigger = target?.closest('.plus-row')?.querySelector<HTMLButtonElement>('.plus-btn');
    plusAt.value = null;
    trigger?.focus();
  } else if (expanded.value) {
    void setExpanded(false);
  }
}
function onDragStart(list: FlowStep[], index: number, ev: DragEvent): void {
  dragState.value = { list, index };
  if (ev.dataTransfer) {
    ev.dataTransfer.effectAllowed = 'move';
    try {
      ev.dataTransfer.setData('text/plain', String(index));
    } catch {
      /* 忽略 */
    }
  }
}
function onDrop(list: FlowStep[], index: number): void {
  if (readOnly.value) {
    dragState.value = null;
    return;
  }
  const d = dragState.value;
  dragState.value = null;
  if (!d || d.list !== list || d.index === index) return;
  const [moved] = list.splice(d.index, 1);
  if (moved) list.splice(d.index < index ? index - 1 : index, 0, moved);
  markDirty();
}

/* ---------- 节点摘要文本 ---------- */
function recipientText(cfg: Record<string, unknown>): string {
  const type = cfgStr(cfg, 'recipientsType');
  if (type === 'USER') {
    return t('attendance.flows.nodeSub.recipientUser', {
      names: userNames(cfgNumArray(cfg, 'userIds')) || t('attendance.flows.nodeSub.notSelected'),
    });
  }
  if (type === 'ROLE') {
    return t('attendance.flows.nodeSub.recipientRole', { role: roleLabel(cfgStr(cfg, 'role')) });
  }
  if (type === 'FIELD') {
    return t('attendance.flows.nodeSub.recipientField', {
      field: cfgStr(cfg, 'field') || t('attendance.flows.nodeSub.notFilled'),
    });
  }
  return t('attendance.flows.nodeSub.notSet');
}
function ruleText(s: FlowStep): string {
  const notSelected = t('attendance.flows.nodeSub.notSelected');
  const notFilled = t('attendance.flows.nodeSub.notFilled');
  switch (s.ruleType) {
    case 'SPECIFIC_USER':
      return t('attendance.flows.nodeSub.specificUsers', { names: userNames(s.userIds) || notSelected });
    case 'ROLE':
      return t('attendance.flows.nodeSub.recipientRole', { role: roleLabel(s.role) });
    case 'DEPT_MANAGER':
      return t('attendance.flows.nodeSub.deptManager');
    case 'MULTI_LEVEL_MANAGER':
      return t('attendance.flows.nodeSub.multiLevel', { level: s.deptLevel ?? '?' });
    case 'DIRECT_MANAGER':
      return t('attendance.flows.nodeSub.directManager');
    case 'DEPT_CONTACT':
      return t('attendance.flows.nodeSub.deptContact');
    case 'SELF':
      return t('attendance.flows.nodeSub.self');
    case 'SELF_SELECT':
      return t('attendance.flows.nodeSub.selfSelect');
    case 'FORM_FIELD':
      return t('attendance.flows.nodeSub.formFieldSub', { field: s.formField || notFilled });
    case 'FROM_VARIABLE':
      return t('attendance.flows.nodeSub.variableSub', { name: s.variableName || notFilled });
    case 'THIRD_PARTY':
      return t('attendance.flows.nodeSub.thirdParty');
    case 'SUPERIOR':
      return t('attendance.flows.nodeSub.superior');
    case 'ANY_ONE':
      return t('attendance.flows.nodeSub.anyOne', { names: userNames(s.userIds) || notSelected });
    case 'ALL':
      return t('attendance.flows.nodeSub.allUsers', { names: userNames(s.userIds) || notSelected });
    default:
      return '';
  }
}
function nodeSub(s: FlowStep): string {
  const cfg = peekCfg(s);
  if (s.kind === 'CC') {
    const stage =
      s.ccStage === 'START'
        ? ` · ${t('attendance.flows.cc.stage.START')}`
        : s.ccStage === 'END'
          ? ` · ${t('attendance.flows.cc.stage.END')}`
          : '';
    return (
      t('attendance.flows.nodeSub.ccSub', {
        names: userNames(s.userIds) || t('attendance.flows.nodeSub.notSelected'),
      }) + stage
    );
  }
  if (s.kind === 'MESSAGE') {
    const content = cfgStr(cfg, 'content');
    return (
      t('attendance.flows.nodeSub.notifySub', { recipients: recipientText(cfg) }) +
      (content ? ` · ${content.slice(0, 24)}` : '')
    );
  }
  if (s.kind === 'EMAIL') {
    return t('attendance.flows.nodeSub.emailSub', {
      subject: cfgStr(cfg, 'subject') || t('attendance.flows.nodeSub.emailNoSubject'),
      recipients: recipientText(cfg),
    });
  }
  if (s.kind === 'CARD') {
    const base =
      cfgStr(cfg, 'action') === 'UPDATE'
        ? t('attendance.flows.insertItem.CARD_UPDATE')
        : t('attendance.flows.insertItem.CARD_SEND');
    const title = cfgStr(cfg, 'title');
    return title ? `${base}：${title}` : base;
  }
  if (s.kind === 'DATA') {
    return t('attendance.flows.nodeSub.dataSub', { operation: dataOpLabel(cfgStr(cfg, 'operation')) });
  }
  if (s.kind === 'SCRIPT') {
    return t('attendance.flows.nodeSub.scriptSub', {
      state: (s.script?.script ?? '').trim()
        ? t('attendance.flows.nodeSub.scriptConfigured')
        : t('attendance.flows.nodeSub.scriptEmpty'),
    });
  }
  if (s.kind === 'SUBFLOW') {
    const code = cfgStr(cfg, 'targetFlowCode');
    return t('attendance.flows.nodeSub.subflowSub', {
      name: code ? subflowLabel(code) : t('attendance.flows.nodeSub.subflowNotSelected'),
    });
  }
  if (s.kind === 'CONNECTOR') {
    return t('attendance.flows.nodeSub.connectorSub', {
      service: cfgStr(cfg, 'service') || t('attendance.flows.nodeSub.connectorNotConfigured'),
    });
  }
  let text = ruleText(s);
  if (s.kind === 'APPROVER') {
    if (['ROLE', 'ANY_ONE', 'ALL'].includes(s.ruleType ?? '')) {
      text +=
        s.multiMode === 'ALL'
          ? ` · ${multiModeShort('ALL')}`
          : s.multiMode === 'RATIO'
            ? ` · ${t('attendance.flows.nodeSub.ratioSub', { ratio: s.ratioValue ?? '?' })}`
            : s.multiMode === 'COUNT'
              ? ` · ${t('attendance.flows.nodeSub.countSub', { count: s.countValue ?? '?' })}`
              : ` · ${multiModeShort('ANY')}`;
    }
    if (s.approvalType === 'AUTO_PASS') text += ` · ${approvalTypeLabel('AUTO_PASS')}`;
    if (s.approvalType === 'AUTO_REJECT') text += ` · ${approvalTypeLabel('AUTO_REJECT')}`;
  }
  if (s.kind === 'HANDLER' && s.multiMode === 'SEQUENTIAL') {
    text += ` · ${multiModeShort('SEQUENTIAL')}`;
  }
  if (s.conditionMode && s.conditionMode !== 'FIXED') {
    text += ` · ${t('attendance.flows.nodeSub.conditionApproverSub')}`;
  }
  if (s.emptyHandler === 'TO_ADMIN') text += ` · ${t('attendance.flows.nodeSub.emptyToAdmin')}`;
  return text;
}
function branchStepSub(s: FlowStep): string {
  return t(`attendance.flows.branchSub.${s.kind}`);
}
function groupText(g: FlowConditionGroup): string {
  const parts = (g.conditions ?? []).map((c) => {
    if (c.op === 'hasValue') return t('attendance.flows.condHasValue', { field: fieldLabel(c.field) });
    if (c.op === 'noValue') return t('attendance.flows.condNoValue', { field: fieldLabel(c.field) });
    const v = !c.value ? (c.values ?? []).join(',') || '?' : c.value;
    // subType 值显示为类型名（假期类型名/子类型文案），其余原样
    const shown =
      c.field === 'subType'
        ? (subTypeOptionsFor.value.find((o) => o.value === v)?.label ?? v)
        : v;
    return t('attendance.flows.condText', { field: fieldLabel(c.field), op: opLabel(c.op), value: shown });
  });
  for (const sub of g.groups ?? []) parts.push(`(${groupText(sub)})`);
  return parts.join(t('attendance.flows.joinAnd'));
}
function branchConditionText(step: FlowStep, branch: FlowBranch): string {
  if (step.kind === 'PARALLEL') return t('attendance.flows.branch.simultaneous');
  const cond =
    !branch.groups?.length
      ? t('attendance.flows.branch.otherCase')
      : branch.groups.map(groupText).join(t('attendance.flows.joinOr'));
  if (step.kind === 'ROUTE') {
    const target = routeTargetOptions(step).find((o) => o.value === branch.targetStepId);
    return target
      ? t('attendance.flows.branch.routeJump', { cond, target: target.label })
      : cond;
  }
  return cond;
}
/** 路由目标：本路由步骤之后的顶层审批/办理节点。 */
function routeTargetOptions(routeStep: FlowStep): Array<{ value: string; label: string }> {
  const steps = flow.value?.steps ?? [];
  const idx = steps.indexOf(routeStep);
  return steps
    .slice(idx + 1)
    .filter((s) => s.kind === 'APPROVER' || s.kind === 'HANDLER')
    .map((s) => ({ value: s.id ?? '', label: s.name ?? kindLabel(s.kind) }));
}
/** 全部审批/办理节点（回退、超时跳转目标用）。值优先用已发布节点的 nodeCode，新节点用前端 id。 */
function allTaskNodeOptions(excludeNode: FlowStep): Array<{ value: string; label: string }> {
  const opts: Array<{ value: string; label: string }> = [];
  const walk = (steps: FlowStep[]): void => {
    for (const s of steps) {
      if ((s.kind === 'APPROVER' || s.kind === 'HANDLER') && s !== excludeNode) {
        opts.push({ value: s.nodeCode || s.id || '', label: s.name ?? kindLabel(s.kind) });
      }
      for (const b of s.branches ?? []) walk(b.nodes ?? []);
    }
  };
  walk(flow.value?.steps ?? []);
  return opts;
}

/* ---------- 编辑操作 ---------- */
function newGroup(): FlowConditionGroup {
  return {
    conditions: [{ field: defaultField.value, op: 'gt', value: '', values: [] }],
    groups: [],
  };
}
function defaultBranch(name: string, withCondition: boolean): FlowBranch {
  return {
    id: nid(),
    name,
    groups: withCondition ? [newGroup()] : [],
    nodes: [],
    targetStepId: '',
    targetNodeCode: null,
  };
}
function newStep(kind: string, preset: Record<string, string> = {}): FlowStep {
  const step = blankStep(kind, kindLabel(kind));
  if (kind === 'APPROVER' || kind === 'HANDLER') {
    step.ruleType = kind === 'APPROVER' ? 'DEPT_MANAGER' : 'ROLE';
    step.role = 'HR';
    step.multiMode = 'ANY';
    step.approvalType = 'MANUAL';
    step.emptyHandler = 'SKIP';
    step.allowEmptySubmit = false;
    step.conditionMode = 'FIXED';
    ensureStepDefaults(step);
    return step;
  }
  if (kind === 'CC') step.ccStage = 'NODE';
  if (kind === 'CARD') {
    const cfg = ensureCardCfg(step);
    cfg.action = preset.action || 'SEND';
    step.name = t(`attendance.flows.insertItem.CARD_${cfg.action}`);
  }
  if (kind === 'DATA') {
    const cfg = ensureDataCfg(step);
    cfg.operation = preset.operation || 'CREATE';
    step.name = dataOpLabel(cfg.operation);
  }
  if (isBranchKind(kind)) {
    const b1 = defaultBranch(t('attendance.flows.branch.defaultName', { index: 1 }), true);
    const b2 = defaultBranch(t('attendance.flows.branch.otherCase'), false);
    step.branches =
      kind === 'PARALLEL'
        ? [
            defaultBranch(t('attendance.flows.branch.defaultName', { index: 1 }), false),
            defaultBranch(t('attendance.flows.branch.defaultName', { index: 2 }), false),
          ]
        : [b1, b2];
  }
  ensureStepDefaults(step);
  return step;
}
function plusGroupsFor(list: FlowStep[]): InsertGroup[] {
  const top = list === flow.value?.steps;
  return PLUS_GROUPS.map((g) => ({
    labelKey: g.labelKey,
    items: g.items.filter(
      (it) => top || (BRANCH_ALLOWED_KINDS as readonly string[]).includes(it.kind),
    ),
  })).filter((g) => g.items.length);
}
function insertControlProps(list: FlowStep[], index: number) {
  return {
    groups: plusGroupsFor(list),
    readonly: readOnly.value,
    open: plusAt.value?.list === list && plusAt.value.index === index,
  };
}
function togglePlus(list: FlowStep[], index: number): void {
  if (readOnly.value) return;
  plusAt.value =
    plusAt.value?.list === list && plusAt.value.index === index ? null : { list, index };
}
function insertStep(list: FlowStep[], index: number, item: InsertItem): void {
  if (readOnly.value || !flow.value) return;
  const step = newStep(item.kind, item.preset ?? {});
  list.splice(index, 0, step);
  plusAt.value = null;
  if (list === flow.value.steps) {
    sel.value = { target: 'step', step };
  } else {
    let placed = false;
    for (const s of flow.value.steps) {
      for (const b of s.branches ?? []) {
        if (b.nodes === list) {
          sel.value = { target: 'node', step: s, branch: b, node: step };
          placed = true;
          break;
        }
      }
      if (placed) break;
    }
    if (!placed) sel.value = { target: 'step', step };
  }
  markDirty();
}
function moveNode(list: FlowStep[], index: number, dir: number): void {
  if (readOnly.value) return;
  const j = index + dir;
  if (j < 0 || j >= list.length) return;
  const [moved] = list.splice(index, 1);
  if (moved) list.splice(j, 0, moved);
  markDirty();
}
async function deleteNode(list: FlowStep[], index: number): Promise<void> {
  if (readOnly.value) return;
  try {
    await ElMessageBox.confirm(
      t('attendance.flows.msg.deleteNodeConfirm'),
      t('attendance.flows.msg.deleteNodeTitle'),
      { type: 'warning' },
    );
  } catch {
    return;
  }
  const [removed] = list.splice(index, 1);
  if (
    sel.value &&
    ((sel.value.target === 'step' && sel.value.step === removed) ||
      (sel.value.target === 'node' && sel.value.node === removed) ||
      (sel.value.target === 'branch' && sel.value.step === removed))
  ) {
    sel.value = null;
  }
  markDirty();
}
function reIdStep(step: FlowStep): void {
  step.id = nid();
  step.nodeCode = null;
  for (const b of step.branches ?? []) {
    b.id = nid();
    for (const n of b.nodes ?? []) reIdStep(n);
  }
}
function copyStep(index: number): void {
  if (readOnly.value || !flow.value) return;
  const source = flow.value.steps[index];
  if (!source) return;
  const clone = JSON.parse(JSON.stringify(source)) as FlowStep;
  reIdStep(clone);
  clone.name = `${clone.name ?? ''}${t('attendance.flows.branch.copySuffix')}`;
  flow.value.steps.splice(index + 1, 0, clone);
  markDirty();
}
function copyBranch(step: FlowStep, bi: number): void {
  if (readOnly.value) return;
  const source = step.branches?.[bi];
  if (!source || !step.branches) return;
  const clone = JSON.parse(JSON.stringify(source)) as FlowBranch;
  clone.id = nid();
  for (const n of clone.nodes ?? []) reIdStep(n);
  clone.name = `${clone.name ?? ''}${t('attendance.flows.branch.copySuffix')}`;
  step.branches.splice(bi + 1, 0, clone);
  markDirty();
}
async function deleteBranch(step: FlowStep, bi: number): Promise<void> {
  if (readOnly.value || !step.branches || step.branches.length <= 1) return;
  try {
    await ElMessageBox.confirm(
      t('attendance.flows.msg.deleteBranchConfirm'),
      t('attendance.flows.msg.deleteBranchTitle'),
      { type: 'warning' },
    );
  } catch {
    return;
  }
  const [removed] = step.branches.splice(bi, 1);
  if (sel.value?.target === 'branch' && sel.value.branch === removed) sel.value = null;
  markDirty();
}
function deleteSelectedNode(): void {
  if (readOnly.value || !panelNode.value || !flow.value) return;
  const node = panelNode.value;
  const removeFrom = (list: FlowStep[]): boolean => {
    const i = list.indexOf(node);
    if (i < 0) return false;
    list.splice(i, 1);
    return true;
  };
  if (removeFrom(flow.value.steps)) {
    sel.value = null;
    markDirty();
    return;
  }
  for (const s of flow.value.steps) {
    for (const b of s.branches ?? []) {
      if (b.nodes && removeFrom(b.nodes)) {
        sel.value = null;
        markDirty();
        return;
      }
    }
  }
}
function onRuleTypeChange(node: FlowStep): void {
  if (node.ruleType === 'SPECIFIC_USER' && (node.userIds?.length ?? 0) > 1) {
    node.userIds = node.userIds?.slice(0, 1) ?? [];
  }
  markDirty();
}
function addConditionApprover(node: FlowStep): void {
  if (readOnly.value) return;
  node.conditionApprovers = node.conditionApprovers ?? [];
  const step = blankStep('APPROVER', '');
  step.ruleType = 'DEPT_MANAGER';
  step.role = 'HR';
  step.multiMode = 'ANY';
  node.conditionApprovers.push({ groups: [newGroup()], step });
  markDirty();
}
function removeConditionApprover(node: FlowStep, i: number): void {
  if (readOnly.value) return;
  node.conditionApprovers?.splice(i, 1);
  markDirty();
}

/* ---------- 脚本测试运行（后端安全子集解释器） ---------- */
const scriptTestInput = ref('{}');
const scriptTestResult = ref('');
const scriptTesting = ref(false);
async function runScriptTest(): Promise<void> {
  if (guardEdit() || !flow.value || !panelNode.value) return;
  const script = panelNode.value.script?.script ?? '';
  if (!script.trim()) {
    ElMessage.warning(t('attendance.flows.script.emptyWarn'));
    return;
  }
  let input: Record<string, unknown> = {};
  try {
    const parsed: unknown = JSON.parse(scriptTestInput.value || '{}');
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) throw new Error('not-object');
    input = parsed as Record<string, unknown>;
  } catch {
    ElMessage.warning(t('attendance.flows.script.invalidJson'));
    return;
  }
  scriptTesting.value = true;
  try {
    const res = await attendanceApi.testFlowScript(flow.value.flowCode, script, input);
    scriptTestResult.value =
      res.ok === true
        ? t('attendance.flows.script.testOk', { outputs: JSON.stringify(res.outputs ?? {}) })
        : t('attendance.flows.script.testFailed', { message: String(res.error ?? '') });
  } catch (e) {
    scriptTestResult.value = t('attendance.flows.script.testFailed', { message: errText(e) });
  } finally {
    scriptTesting.value = false;
  }
}

/* ---------- 保存前校验 ---------- */
function hasAnyCondition(groups: FlowConditionGroup[] | null | undefined): boolean {
  for (const g of groups ?? []) {
    if ((g.conditions ?? []).length) return true;
    if (hasAnyCondition(g.groups)) return true;
  }
  return false;
}
function validateFlow(): string | null {
  if (!flow.value) return null;
  if (totalNodeCount.value > 100) {
    return t('attendance.flows.validate.nodeLimit', { count: totalNodeCount.value });
  }
  if (countSubflows(flow.value.steps) > 3) return t('attendance.flows.validate.subflowLimit');
  const errs: string[] = [];
  const checkNode = (s: FlowStep): void => {
    const where = s.name || kindLabel(s.kind);
    const push = (key: string): void => {
      errs.push(t('attendance.flows.validate.where', { name: where, message: t(key) }));
    };
    if (s.kind === 'APPROVER' || s.kind === 'HANDLER') {
      if (s.multiMode === 'RATIO' && !(s.ratioValue != null && s.ratioValue >= 1 && s.ratioValue <= 100)) {
        push('attendance.flows.validate.ratio');
      }
      if (s.multiMode === 'COUNT' && !(s.countValue != null && s.countValue >= 1)) {
        push('attendance.flows.validate.count');
      }
      if (
        s.ruleType === 'MULTI_LEVEL_MANAGER' &&
        !(s.deptLevel != null && s.deptLevel >= 1 && s.deptLevel <= 20)
      ) {
        push('attendance.flows.validate.deptLevel');
      }
      if (s.ruleType === 'FROM_VARIABLE' && !(s.variableName ?? '').trim()) {
        push('attendance.flows.validate.variable');
      }
      if (s.ruleType === 'FORM_FIELD' && !(s.formField ?? '').trim()) {
        push('attendance.flows.validate.formField');
      }
      if (s.conditionMode === 'CONDITION' || s.conditionMode === 'MULTI_CONDITION') {
        const list = s.conditionApprovers ?? [];
        if (!list.length) push('attendance.flows.validate.conditionApproverRequired');
        list.forEach((ca, i) => {
          if (!hasAnyCondition(ca.groups)) {
            errs.push(
              t('attendance.flows.validate.where', {
                name: where,
                message: t('attendance.flows.validate.conditionRequired', { index: i + 1 }),
              }),
            );
          }
        });
      }
    }
    if (s.kind === 'SCRIPT' && !(s.script?.script ?? '').trim()) {
      push('attendance.flows.validate.scriptRequired');
    }
    if (s.kind === 'SUBFLOW') {
      const target = cfgStr(peekCfg(s), 'targetFlowCode');
      if (!target) push('attendance.flows.validate.subflowTarget');
      else if (target === flow.value?.flowCode) push('attendance.flows.validate.subflowSelf');
    }
    if (s.kind === 'DATA' && !cfgStr(peekCfg(s), 'operation')) {
      push('attendance.flows.validate.dataOperation');
    }
  };
  const walk = (steps: FlowStep[]): void => {
    for (const s of steps) {
      checkNode(s);
      for (const b of s.branches ?? []) walk(b.nodes ?? []);
    }
  };
  walk(flow.value.steps);
  if (!errs.length) return null;
  const first = errs[0] as string;
  return errs.length > 1
    ? t('attendance.flows.validate.more', { message: first, count: errs.length })
    : first;
}

/* ---------- 保存 / 发布 ---------- */
function fixConds(groups: FlowConditionGroup[] | null | undefined): void {
  for (const g of groups ?? []) {
    for (const c of g.conditions ?? []) {
      if (c.op === 'in' || c.op === 'notIn') {
        c.values = (c.value ?? '')
          .split(',')
          .map((x) => x.trim())
          .filter(Boolean);
      }
      if (c.op === 'hasValue' || c.op === 'noValue') {
        c.value = '';
        c.values = [];
      }
    }
    fixConds(g.groups);
  }
}
function toSaveDto(): FlowDefinition {
  const dto = JSON.parse(JSON.stringify(flow.value)) as FlowDefinition;
  // targetNodeCode 是解析产物，保存时以后端按 targetStepId 重建为准，清空避免 stale 值
  const strip = (steps: FlowStep[]): void => {
    for (const s of steps) {
      for (const b of s.branches ?? []) {
        b.targetNodeCode = null;
        fixConds(b.groups);
        strip(b.nodes ?? []);
      }
      for (const ca of s.conditionApprovers ?? []) fixConds(ca.groups);
    }
  };
  strip(dto.steps);
  return dto;
}

async function saveDraft(): Promise<boolean> {
  if (guardEdit() || !flow.value) return false;
  const err = validateFlow();
  if (err) {
    ElMessage.error(err);
    return false;
  }
  saving.value = true;
  try {
    // 尚无定义（definitionId 为空）时走新建；指向已发布版时后端生成新草稿，指向草稿时原地更新
    const saved = flow.value.definitionId
      ? await attendanceApi.updateFlowDraft(flow.value.definitionId, toSaveDto())
      : await attendanceApi.createFlow(toSaveDto());
    flow.value = normalize(saved);
    dirty.value = false;
    sel.value = null;
    plusAt.value = null;
    ElMessage.success(t('attendance.flows.msg.draftSaved'));
    void loadFlows();
    return true;
  } catch (e) {
    ElMessage.error(t('attendance.saveFailed', { message: errText(e) }));
    return false;
  } finally {
    saving.value = false;
  }
}

async function publishCurrent(): Promise<void> {
  if (guardEdit() || !flow.value) return;
  if (dirty.value || !flow.value.definitionId) {
    if (!(await saveDraft())) return; // 保存失败时不发布
  }
  if (!flow.value?.definitionId) return;
  saving.value = true;
  try {
    flow.value = normalize(await attendanceApi.publishFlow(flow.value.definitionId));
    dirty.value = false;
    sel.value = null;
    ElMessage.success(t('attendance.flows.msg.published'));
    void loadFlows();
  } catch (e) {
    ElMessage.error(t('attendance.flows.msg.publishFailed', { message: errText(e) }));
  } finally {
    saving.value = false;
  }
}

/* ---------- 列表与版本操作 ---------- */
const versionsVisible = ref(false);
const versions = ref<FlowVersion[]>([]);
const versionsFlowCode = ref('');
const versionsFlowName = ref('');

async function openVersions(row: FlowDefinition): Promise<void> {
  versionsFlowCode.value = row.flowCode;
  versionsFlowName.value = row.flowName || row.flowCode;
  try {
    versions.value = await attendanceApi.listFlowVersions(row.flowCode);
    versionsVisible.value = true;
  } catch (e) {
    ElMessage.error(t('attendance.flows.msg.loadVersionsFailed', { message: errText(e) }));
  }
}
async function refreshVersionsAndList(): Promise<void> {
  try {
    versions.value = await attendanceApi.listFlowVersions(versionsFlowCode.value);
  } catch {
    /* 列表刷新兜底 */
  }
  await loadFlows();
  // 设计器正打开同一流程时同步刷新定义（无未保存修改才覆盖）
  if (mode.value === 'designer' && flow.value?.flowCode === versionsFlowCode.value && !dirty.value) {
    const row = flows.value.find((f) => f.flowCode === versionsFlowCode.value);
    if (row) {
      const dto = await attendanceApi.getFlow(row.flowCode).catch(() => null);
      if (dto) {
        const edit =
          dto.hasDraft && dto.draftDefinitionId
            ? await attendanceApi.getFlowById(dto.draftDefinitionId).catch(() => dto)
            : dto;
        flow.value = normalize(edit);
        sel.value = null;
      }
    }
  }
}

type VersionAction = 'publish' | 'unpublish' | 'enable' | 'disable';
async function versionAction(action: VersionAction, definitionId: number, version: string | null): Promise<void> {
  if (guardEdit()) return;
  try {
    if (action === 'publish') await attendanceApi.publishFlow(definitionId);
    else if (action === 'unpublish') await attendanceApi.unpublishFlow(definitionId);
    else if (action === 'enable') await attendanceApi.enableFlow(definitionId);
    else await attendanceApi.disableFlow(definitionId);
    const msgKey = {
      publish: 'attendance.flows.msg.versionPublished',
      unpublish: 'attendance.flows.msg.unpublished',
      enable: 'attendance.flows.msg.enabled',
      disable: 'attendance.flows.msg.disabled',
    }[action];
    ElMessage.success(t(msgKey, { version: version ?? '' }));
    if (versionsVisible.value) await refreshVersionsAndList();
    else await loadFlows();
  } catch (e) {
    ElMessage.error(t('attendance.flows.msg.operationFailed', { message: errText(e) }));
  }
}

async function deleteDraftVersion(v: FlowVersion): Promise<void> {
  if (guardEdit()) return;
  try {
    await ElMessageBox.confirm(
      t('attendance.flows.msg.deleteDraftConfirm', { version: v.version ?? '' }),
      t('attendance.flows.msg.deleteDraftTitle'),
      { type: 'warning' },
    );
  } catch {
    return;
  }
  try {
    await attendanceApi.deleteFlowDraft(v.definitionId);
    ElMessage.success(t('attendance.flows.msg.draftDeleted'));
    await refreshVersionsAndList();
  } catch (e) {
    ElMessage.error(t('attendance.flows.msg.deleteFailed', { message: errText(e) }));
  }
}

/** 列表行启停对象：当前已发布定义。 */
function listState(row: FlowDefinition): string {
  return versionStateOf(row);
}

/* ---------- 流程预览 / 测试 ---------- */
interface PreviewBranch {
  name: string;
  matched: boolean;
  nodes: PreviewStep[];
}
interface PreviewStep {
  id: string;
  name: string;
  kind: string;
  ruleText: string;
  summary: string;
  multiMode: string;
  approvalType: string;
  handlers: string[];
  branches: PreviewBranch[];
}
interface PreviewResult {
  flowName: string;
  versionState: string;
  initiatorFieldPermissions: Array<{ field: string; permission: string }>;
  steps: PreviewStep[];
}
const testVisible = ref(false);
const testLoading = ref(false);
const testResult = ref<PreviewResult | null>(null);
const testForm = reactive<{ days: number | null; hours: number | null; subType: string; dept: string }>({
  days: null,
  hours: null,
  subType: '',
  dept: '',
});

function asRecord(v: unknown): Record<string, unknown> {
  return v && typeof v === 'object' && !Array.isArray(v) ? (v as Record<string, unknown>) : {};
}
function asArray(v: unknown): unknown[] {
  return Array.isArray(v) ? v : [];
}
function asStr(v: unknown): string {
  return typeof v === 'string' ? v : v == null ? '' : String(v);
}
function parsePreviewStep(raw: unknown): PreviewStep {
  const r = asRecord(raw);
  return {
    id: asStr(r.id) || nid(),
    name: asStr(r.name),
    kind: asStr(r.kind),
    ruleText: asStr(r.ruleText),
    summary: asStr(r.summary),
    multiMode: asStr(r.multiMode),
    approvalType: asStr(r.approvalType),
    handlers: asArray(r.handlers).map((h) => asStr(asRecord(h).name)).filter(Boolean),
    branches: asArray(r.branches).map((b) => {
      const br = asRecord(b);
      return {
        name: asStr(br.name),
        matched: br.matched === true,
        nodes: asArray(br.nodes).map(parsePreviewStep),
      };
    }),
  };
}
function openTest(): void {
  testResult.value = null;
  testVisible.value = true;
}
async function runTest(): Promise<void> {
  if (!flow.value) return;
  testLoading.value = true;
  try {
    const res = await attendanceApi.previewFlow(flow.value.flowCode, {
      ...(testForm.days != null ? { days: testForm.days } : {}),
      ...(testForm.hours != null ? { hours: testForm.hours } : {}),
      ...(testForm.subType ? { subType: testForm.subType } : {}),
      ...(testForm.dept ? { dept: testForm.dept } : {}),
    });
    testResult.value = {
      flowName: asStr(res.flowName),
      versionState: asStr(res.versionState),
      initiatorFieldPermissions: asArray(res.initiatorFieldPermissions).map((p) => {
        const r = asRecord(p);
        return { field: asStr(r.field), permission: asStr(r.permission) };
      }),
      steps: asArray(res.steps).map(parsePreviewStep),
    };
  } catch (e) {
    ElMessage.error(t('attendance.flows.msg.previewFailed', { message: errText(e) }));
  } finally {
    testLoading.value = false;
  }
}

onMounted(async () => {
  await Promise.all([loadFlows(), loadAux()]);
});
</script>

<template>
  <div class="flow-page">
    <section class="bf-page-header">
      <div>
        <div class="flex items-center gap-2.5">
          <Workflow class="w-5 h-5" style="color: var(--bf-accent)" />
          <h1 class="text-xl font-bold tracking-tight">{{ t('attendance.flows.title') }}</h1>
          <el-tag v-if="readOnly" size="small" type="info">{{ t('attendance.flows.readonlyTag') }}</el-tag>
        </div>
        <p class="text-sm mt-1" style="color: var(--bf-text-secondary)">
          {{ t('attendance.flows.subtitle') }}
        </p>
      </div>
      <div class="flex items-center gap-2">
        <el-button v-if="mode === 'designer'" @click="backToList">
          {{ t('attendance.flows.backToList') }}
        </el-button>
        <el-button :loading="listLoading" @click="loadFlows">
          <RefreshCw class="w-4 h-4 mr-1.5" aria-hidden="true" />{{ t('common.refresh') }}
        </el-button>
      </div>
    </section>

    <!-- 流程列表 -->
    <section v-if="mode === 'list'" class="bf-card p-4">
      <div class="flex items-center justify-between flex-wrap gap-2 mb-3">
        <h2 class="text-base font-semibold m-0">{{ t('attendance.flows.listTitle') }}</h2>
        <span class="muted">{{ t('attendance.flows.listSummary', { count: flows.length }) }}</span>
      </div>
      <el-table v-loading="listLoading" :data="flows" stripe style="width: 100%">
        <el-table-column :label="t('attendance.flows.columns.flowName')" min-width="200">
          <template #default="{ row }">
            <div class="font-medium">{{ row.flowName || row.flowCode }}</div>
            <span class="bf-mono-pill">{{ row.flowCode }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('attendance.flows.columns.type')" width="110">
          <template #default="{ row }">
            {{ row.type ? t(`attendance.flows.type.${row.type}`) : '—' }}
          </template>
        </el-table-column>
        <el-table-column :label="t('attendance.flows.columns.version')" width="90">
          <template #default="{ row }">
            {{ row.version ? t('attendance.flows.versionValue', { version: row.version }) : '—' }}
          </template>
        </el-table-column>
        <el-table-column :label="t('attendance.flows.columns.versionState')" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="versionStateTagType(listState(row))">
              {{ t(`attendance.flows.versionState.${listState(row)}`) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('attendance.flows.columns.nodeCount')" width="90" align="center">
          <template #default="{ row }">{{ row.nodeCount ?? 0 }}</template>
        </el-table-column>
        <el-table-column :label="t('attendance.flows.columns.hasDraft')" width="130">
          <template #default="{ row }">
            <el-tag v-if="row.hasDraft" size="small" type="warning">
              {{ t('attendance.flows.draftExists', { version: row.draftVersion ?? '' }) }}
            </el-tag>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('common.updatedAt')" width="170">
          <template #default="{ row }">{{ row.updatedAt || '—' }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" min-width="300" fixed="right">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button size="small" type="primary" plain @click="openDesigner(row)">
                <component :is="readOnly ? Eye : Pencil" class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
                {{ readOnly ? t('attendance.flows.view') : t('common.edit') }}
              </el-button>
              <el-button size="small" @click="openVersions(row)">
                <FileClock class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
                {{ t('attendance.flows.versions') }}
              </el-button>
              <el-button
                v-if="row.hasDraft && row.draftDefinitionId"
                v-permission="'attendance:flow:write'"
                size="small"
                type="success"
                plain
                @click="versionAction('publish', row.draftDefinitionId, row.draftVersion)"
              >
                <Rocket class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
                {{ t('attendance.flows.publishDraft') }}
              </el-button>
              <el-button
                v-if="listState(row) === 'ENABLED' && row.definitionId"
                v-permission="'attendance:flow:write'"
                size="small"
                type="warning"
                plain
                @click="versionAction('disable', row.definitionId, row.version)"
              >
                <Power class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
                {{ t('attendance.flows.disable') }}
              </el-button>
              <el-button
                v-if="listState(row) === 'DISABLED' && row.definitionId"
                v-permission="'attendance:flow:write'"
                size="small"
                type="success"
                plain
                @click="versionAction('enable', row.definitionId, row.version)"
              >
                <Power class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
                {{ t('attendance.flows.enable') }}
              </el-button>
            </div>
          </template>
        </el-table-column>
        <template #empty>
          <p class="muted py-6">{{ t('attendance.flows.emptyList') }}</p>
        </template>
      </el-table>
      <p v-if="readOnly" class="version-note">{{ t('attendance.flows.noteReadonly') }}</p>
    </section>

    <!-- 设计器 -->
    <template v-if="mode === 'designer' && flow">
      <section class="bf-card flow-version" :aria-label="t('attendance.flows.currentVersion')">
        <div class="flow-bar">
          <div>
            <div class="flow-version-title">
              <h3>{{ flow.flowName || flow.flowCode }}</h3>
              <span class="bf-mono-pill">{{ flow.flowCode }}</span>
              <el-tag size="small" :type="flow.isPublish === 1 ? 'success' : 'warning'">
                {{
                  !flow.definitionId
                    ? t('attendance.flows.notCreated')
                    : flow.isPublish === 1
                      ? t('attendance.flows.published')
                      : t('attendance.flows.draft')
                }}
              </el-tag>
              <el-tag size="small" effect="plain" :type="versionStateTagType(flowVersionState)">
                {{ t(`attendance.flows.versionState.${flowVersionState}`) }}
              </el-tag>
              <el-tag v-if="dirty" size="small" type="danger">{{ t('attendance.flows.dirtyTag') }}</el-tag>
            </div>
            <p class="flow-version-meta">
              {{
                t('attendance.flows.versionMeta', {
                  version: flow.version ?? '—',
                  updatedAt: flow.updatedAt || '—',
                })
              }}
            </p>
          </div>
          <div class="flow-actions">
            <el-button size="small" @click="openVersions(flow)">
              <FileClock class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
              {{ t('attendance.flows.versions') }}
            </el-button>
            <el-button size="small" @click="openTest">
              <Play class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
              {{ t('attendance.flows.test') }}
            </el-button>
            <el-button
              v-permission="'attendance:flow:write'"
              type="primary"
              plain
              size="small"
              :loading="saving"
              @click="saveDraft"
            >
              <Save class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
              {{ t('attendance.flows.saveDraft') }}
            </el-button>
            <el-button
              v-permission="'attendance:flow:write'"
              type="primary"
              size="small"
              :loading="saving"
              @click="publishCurrent"
            >
              <Rocket class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
              {{ t('attendance.flows.publish') }}
            </el-button>
          </div>
        </div>
        <p v-if="readOnly" class="version-note">{{ t('attendance.flows.noteReadonly') }}</p>
        <p v-else-if="!flow.definitionId" class="version-note">{{ t('attendance.flows.noteNotCreated') }}</p>
        <p v-else-if="flow.isPublish === 1" class="version-note">{{ t('attendance.flows.notePublished') }}</p>
        <p v-else class="version-note">{{ t('attendance.flows.noteDraft') }}</p>
      </section>

      <p v-if="totalNodeCount > 100" class="warn-box" role="alert">
        {{ t('attendance.flows.warn.nodeOver') }}
      </p>
      <p v-else-if="nearNodeLimit" class="warn-box" role="status">
        {{ t('attendance.flows.warn.nodeNear', { count: totalNodeCount }) }}
      </p>

      <div
        class="designer"
        :class="{ readonly: readOnly, 'is-expanded': expanded }"
        @keydown.esc="onWorkspaceEscape"
      >
        <section class="bf-card canvas-frame" aria-labelledby="flow-canvas-title">
          <header class="canvas-toolbar">
            <div class="canvas-heading">
              <span class="canvas-heading-icon"><Workflow aria-hidden="true" /></span>
              <div>
                <h3 id="flow-canvas-title">{{ t('attendance.flows.canvasTitle') }}</h3>
                <span
                  class="muted"
                  :class="{ 'count-warn': nearNodeLimit, 'count-over': totalNodeCount > 100 }"
                >
                  {{ t('attendance.flows.nodeCountOf', { count: totalNodeCount }) }}
                </span>
              </div>
            </div>
            <div class="canvas-tools">
              <div class="zoom-controls" role="group" :aria-label="t('attendance.flows.zoomLabel')">
                <button
                  type="button"
                  :aria-label="t('attendance.flows.zoomOut')"
                  :title="t('attendance.flows.zoomOut')"
                  :disabled="zoom === ZOOM_OPTIONS[0]"
                  @click="changeZoom(-1)"
                >
                  <Minus aria-hidden="true" />
                </button>
                <output :aria-label="t('attendance.flows.zoomCurrent')">{{ zoom }}%</output>
                <button
                  type="button"
                  :aria-label="t('attendance.flows.zoomIn')"
                  :title="t('attendance.flows.zoomIn')"
                  :disabled="zoom === ZOOM_OPTIONS[ZOOM_OPTIONS.length - 1]"
                  @click="changeZoom(1)"
                >
                  <Plus aria-hidden="true" />
                </button>
              </div>
              <button type="button" class="canvas-tool" :disabled="zoom === 100" @click="zoom = 100">
                {{ t('attendance.flows.zoomReset') }}
              </button>
              <button type="button" class="canvas-tool" @click="backToStart">
                <Crosshair aria-hidden="true" />{{ t('attendance.flows.backToStart') }}
              </button>
              <button type="button" class="canvas-tool jump-to-settings" @click="focusSettings">
                {{ t('attendance.flows.viewSettings') }}
              </button>
              <button
                ref="expandButton"
                type="button"
                class="canvas-tool expand-tool"
                :title="expanded ? t('attendance.flows.exitFullscreenHint') : t('attendance.flows.expandWorkspace')"
                @click="setExpanded(!expanded)"
              >
                <component :is="expanded ? Minimize2 : Maximize2" aria-hidden="true" />
                {{ expanded ? t('attendance.flows.exitFullscreen') : t('attendance.flows.fullscreen') }}
              </button>
            </div>
          </header>
          <div
            ref="canvasViewport"
            class="canvas-viewport"
            tabindex="0"
            :aria-label="t('attendance.flows.canvasLabel')"
          >
            <div class="canvas" :style="{ zoom: zoom / 100 }">
              <!-- 发起人（固定开始节点） -->
              <div
                class="flow-node initiator"
                :class="{ selected: sel?.target === 'initiator' }"
                @click="selectInitiator"
              >
                <div class="node-head">
                  <span class="node-icon" style="--node-color: var(--bf-accent)">
                    <UserRound aria-hidden="true" />
                  </span>
                </div>
                <button
                  type="button"
                  class="node-title"
                  :aria-pressed="sel?.target === 'initiator'"
                  @click.stop="selectInitiator"
                >
                  {{ t('attendance.flows.initiator') }}
                </button>
                <div class="node-sub">{{ initiatorSub }}</div>
              </div>
              <FlowInsertControl
                v-bind="insertControlProps(flow.steps, 0)"
                @toggle="togglePlus(flow.steps, 0)"
                @insert="insertStep(flow.steps, 0, $event)"
              />
              <template v-for="(step, i) in flow.steps" :key="step.id ?? i">
                <!-- 简单节点 -->
                <div
                  v-if="!isBranchKind(step.kind)"
                  class="flow-node"
                  :class="{ selected: isSelectedStep(step) }"
                  :draggable="!readOnly"
                  @click="selectStep(step)"
                  @dragstart="onDragStart(flow.steps, i, $event)"
                  @dragover.prevent
                  @drop="onDrop(flow.steps, i)"
                  @dragend="dragState = null"
                >
                  <div class="node-head">
                    <span class="node-icon" :style="{ '--node-color': kindMeta(step.kind).color }">
                      <component :is="kindMeta(step.kind).icon" aria-hidden="true" />
                    </span>
                    <FlowNodeActions
                      v-if="!readOnly"
                      can-move
                      :first="i === 0"
                      :last="i === flow.steps.length - 1"
                      :delete-label="t('attendance.flows.deleteNode')"
                      @move="moveNode(flow.steps, i, $event)"
                      @remove="deleteNode(flow.steps, i)"
                    />
                  </div>
                  <button
                    type="button"
                    class="node-title"
                    :aria-pressed="isSelectedStep(step)"
                    @click.stop="selectStep(step)"
                  >
                    {{ step.name }}
                  </button>
                  <div class="node-badges">
                    <el-tag size="small">{{ kindLabel(step.kind) }}</el-tag>
                  </div>
                  <div class="node-sub">{{ nodeSub(step) }}</div>
                </div>
                <!-- 分支节点：条件 / 并行 / 包容 / 路由 -->
                <div v-else class="branch-block">
                  <div
                    class="branch-head"
                    :class="{ selected: isSelectedStep(step) }"
                    @click="selectStep(step)"
                  >
                    <div class="node-head">
                      <span class="node-icon" :style="{ '--node-color': kindMeta(step.kind).color }">
                        <component :is="kindMeta(step.kind).icon" aria-hidden="true" />
                      </span>
                      <FlowNodeActions
                        v-if="!readOnly"
                        can-move
                        :first="i === 0"
                        :last="i === flow.steps.length - 1"
                        :copy-label="t('attendance.flows.copyBranchStep')"
                        :delete-label="t('attendance.flows.deleteNode')"
                        @move="moveNode(flow.steps, i, $event)"
                        @copy="copyStep(i)"
                        @remove="deleteNode(flow.steps, i)"
                      />
                    </div>
                    <button
                      type="button"
                      class="node-title"
                      :aria-pressed="isSelectedStep(step)"
                      @click.stop="selectStep(step)"
                    >
                      {{ step.name }}
                    </button>
                    <div class="node-badges">
                      <el-tag size="small">{{ kindLabel(step.kind) }}</el-tag>
                    </div>
                    <div class="node-sub">{{ branchStepSub(step) }}</div>
                  </div>
                  <div class="branch-cols">
                    <div
                      v-for="(branch, bi) in step.branches ?? []"
                      :key="branch.id ?? bi"
                      class="branch-col"
                      :class="{ selected: isSelectedBranch(step, branch) }"
                    >
                      <div class="branch-col-head" @click="selectBranch(step, branch)">
                        <div class="branch-col-top">
                          <span class="branch-index" aria-hidden="true">{{ bi + 1 }}</span>
                          <button
                            type="button"
                            class="node-title branch-name"
                            :aria-pressed="isSelectedBranch(step, branch)"
                            @click.stop="selectBranch(step, branch)"
                          >
                            {{ branch.name }}
                          </button>
                          <FlowNodeActions
                            v-if="!readOnly"
                            :copy-label="t('attendance.flows.copyBranch')"
                            :delete-label="t('attendance.flows.deleteBranch')"
                            :delete-disabled="(step.branches?.length ?? 0) <= 1"
                            @copy="copyBranch(step, bi)"
                            @remove="deleteBranch(step, bi)"
                          />
                        </div>
                        <div class="branch-cond">{{ branchConditionText(step, branch) }}</div>
                      </div>
                      <div class="branch-chain">
                        <FlowInsertControl
                          v-bind="insertControlProps(branch.nodes ?? [], 0)"
                          @toggle="togglePlus(branch.nodes ?? [], 0)"
                          @insert="insertStep(branch.nodes ?? [], 0, $event)"
                        />
                        <template v-for="(n, j) in branch.nodes ?? []" :key="n.id ?? j">
                          <div
                            class="flow-node small"
                            :class="{ selected: isSelectedBranchNode(step, branch, n) }"
                            :draggable="!readOnly"
                            @click="selectBranchNode(step, branch, n)"
                            @dragstart="onDragStart(branch.nodes ?? [], j, $event)"
                            @dragover.prevent
                            @drop="onDrop(branch.nodes ?? [], j)"
                            @dragend="dragState = null"
                          >
                            <div class="node-head">
                              <span
                                class="node-icon"
                                :style="{ '--node-color': kindMeta(n.kind).color }"
                              >
                                <component :is="kindMeta(n.kind).icon" aria-hidden="true" />
                              </span>
                              <FlowNodeActions
                                v-if="!readOnly"
                                can-move
                                :first="j === 0"
                                :last="j === (branch.nodes?.length ?? 0) - 1"
                                :delete-label="t('attendance.flows.deleteNode')"
                                @move="moveNode(branch.nodes ?? [], j, $event)"
                                @remove="deleteNode(branch.nodes ?? [], j)"
                              />
                            </div>
                            <button
                              type="button"
                              class="node-title"
                              :aria-pressed="isSelectedBranchNode(step, branch, n)"
                              @click.stop="selectBranchNode(step, branch, n)"
                            >
                              {{ n.name }}
                            </button>
                            <div class="node-badges">
                              <el-tag size="small">{{ kindLabel(n.kind) }}</el-tag>
                            </div>
                            <div class="node-sub">{{ nodeSub(n) }}</div>
                          </div>
                          <FlowInsertControl
                            v-bind="insertControlProps(branch.nodes ?? [], j + 1)"
                            @toggle="togglePlus(branch.nodes ?? [], j + 1)"
                            @insert="insertStep(branch.nodes ?? [], j + 1, $event)"
                          />
                        </template>
                      </div>
                    </div>
                  </div>
                </div>
                <FlowInsertControl
                  v-bind="insertControlProps(flow.steps, i + 1)"
                  @toggle="togglePlus(flow.steps, i + 1)"
                  @insert="insertStep(flow.steps, i + 1, $event)"
                />
              </template>
              <!-- 结束节点 -->
              <div class="flow-node end-node">
                <div class="node-head">
                  <span class="node-icon" style="--node-color: var(--bf-text-secondary)">
                    <CircleCheck aria-hidden="true" />
                  </span>
                </div>
                <div class="node-title">{{ t('attendance.flows.endNode') }}</div>
                <div class="node-sub">{{ t('attendance.flows.endSub') }}</div>
              </div>
            </div>
          </div>
        </section>

        <aside class="bf-card panel" aria-labelledby="flow-settings-title">
          <header class="panel-header">
            <h3 id="flow-settings-title" ref="settingsHeading" tabindex="-1">
              <Settings2 class="w-4 h-4 inline-block mr-1" aria-hidden="true" />
              {{ t('attendance.flows.panelTitle') }}
            </h3>
            <div class="flow-actions">
              <span class="panel-mode">
                {{ readOnly ? t('attendance.flows.readonlyTag') : t('attendance.flows.configTag') }}
              </span>
              <button
                v-if="sel"
                type="button"
                class="canvas-tool flow-settings-link"
                @click="showFlowSettings"
              >
                {{ t('attendance.flows.flowSettings') }}
              </button>
              <button type="button" class="canvas-tool jump-to-canvas" @click="focusCanvas">
                {{ t('attendance.flows.backToCanvas') }}
              </button>
            </div>
          </header>

          <!-- 未选中：流程级配置 -->
          <div v-if="!sel">
            <div class="panel-section flow-settings-section">
              <button
                ref="flowSettingsButton"
                type="button"
                class="section-head"
                :aria-expanded="openSection === 'flowSettings'"
                aria-controls="flow-settings-rules"
                @click="toggleSection('flowSettings')"
              >
                <span>{{ t('attendance.flows.flowSettings') }}</span>
                <component
                  :is="openSection === 'flowSettings' ? ChevronDown : ChevronRight"
                  class="section-chevron"
                  aria-hidden="true"
                />
              </button>
              <div
                v-show="openSection === 'flowSettings'"
                id="flow-settings-rules"
                class="flow-settings-body"
                role="group"
                aria-labelledby="approval-rules-title"
              >
                <h4 id="approval-rules-title">{{ t('attendance.flows.autoApprovalTitle') }}</h4>
                <p class="rule-intro">{{ t('attendance.flows.autoApprovalIntro') }}</p>
                <label v-for="key in AUTO_APPROVAL_KEYS" :key="key" class="approval-rule">
                  <input
                    v-if="flow.autoApproval"
                    v-model="flow.autoApproval[key]"
                    type="checkbox"
                    :disabled="readOnly"
                    :aria-labelledby="`rule-title-${key}`"
                    :aria-describedby="`rule-help-${key}`"
                    @change="markDirty"
                  />
                  <span class="rule-copy">
                    <strong :id="`rule-title-${key}`">
                      {{ t(`attendance.flows.autoRule.${key}.title`) }}
                    </strong>
                    <span :id="`rule-help-${key}`" class="rule-help">
                      {{ t(`attendance.flows.autoRule.${key}.help`) }}
                    </span>
                  </span>
                </label>
                <div v-if="isOvertimeFlow" style="margin-top: 14px">
                  <h4>{{ t('attendance.flows.overtimeConvertTitle') }}</h4>
                  <p class="rule-intro">{{ t('attendance.flows.overtimeConvertIntro') }}</p>
                  <el-select
                    v-model="flow.overtimeConvertMode"
                    :disabled="readOnly"
                    style="width: 100%"
                    @change="markDirty"
                  >
                    <el-option
                      v-for="m in OVERTIME_CONVERT_MODES"
                      :key="m"
                      :value="m"
                      :label="t(`attendance.flows.overtimeConvert.${m}`)"
                    />
                  </el-select>
                </div>
              </div>
            </div>
            <p class="panel-hint">
              {{ readOnly ? t('attendance.flows.panelHintReadonly') : t('attendance.flows.panelHintEdit') }}
            </p>
          </div>

          <!-- 发起人 -->
          <div v-else-if="sel.target === 'initiator' && flow.initiatorConfig">
            <h3>{{ t('attendance.flows.initiator') }}</h3>
            <el-form label-position="top">
              <div class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('initiator')">
                  <span>{{ t('attendance.flows.section.initiator') }}</span>
                  <component
                    :is="openSection === 'initiator' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'initiator'" class="section-body">
                  <el-form-item :label="t('attendance.flows.initiatorCfg.submitScope')">
                    <el-select
                      v-model="flow.initiatorConfig.submitScope"
                      style="width: 100%"
                      @change="markDirty"
                    >
                      <el-option value="ALL" :label="t('attendance.flows.initiatorCfg.scopeAll')" />
                      <el-option value="ROLE" :label="t('attendance.flows.initiatorCfg.scopeRole')" />
                      <el-option value="USER" :label="t('attendance.flows.initiatorCfg.scopeUser')" />
                    </el-select>
                  </el-form-item>
                  <el-form-item
                    v-if="flow.initiatorConfig.submitScope === 'ROLE'"
                    :label="t('attendance.flows.initiatorCfg.submitRoles')"
                  >
                    <el-select
                      v-model="flow.initiatorConfig.submitRoles"
                      multiple
                      style="width: 100%"
                      @change="markDirty"
                    >
                      <el-option
                        v-for="r in ROLE_VALUES"
                        :key="r"
                        :value="r"
                        :label="t(`attendance.flows.role.${r}`)"
                      />
                    </el-select>
                  </el-form-item>
                  <el-form-item
                    v-if="flow.initiatorConfig.submitScope === 'USER'"
                    :label="t('attendance.flows.initiatorCfg.submitUsers')"
                  >
                    <el-select
                      v-model="flow.initiatorConfig.submitUserIds"
                      multiple
                      filterable
                      style="width: 100%"
                      @change="markDirty"
                    >
                      <el-option
                        v-for="u in userOptions"
                        :key="u.value"
                        :value="u.value"
                        :label="u.label"
                      />
                    </el-select>
                  </el-form-item>
                </div>
              </div>
              <div class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('initiatorFields')">
                  <span>{{ t('attendance.flows.section.fields') }}</span>
                  <component
                    :is="openSection === 'initiatorFields' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'initiatorFields'" class="section-body">
                  <FlowFieldPermissions
                    v-if="flow.initiatorConfig.fieldPermissions"
                    :list="flow.initiatorConfig.fieldPermissions"
                    :intro="t('attendance.flows.fieldPerm.introInitiator')"
                    :readonly="readOnly"
                    @change="markDirty"
                  />
                </div>
              </div>
            </el-form>
          </div>

          <!-- 分支步骤 -->
          <div v-else-if="panelBranchStep">
            <h3>{{ t('attendance.flows.nodeSettingsTitle', { kind: kindLabel(panelBranchStep.kind) }) }}</h3>
            <el-form label-position="top">
              <el-form-item :label="t('attendance.flows.branch.stepName')">
                <el-input v-model="panelBranchStep.name" @input="markDirty" />
              </el-form-item>
            </el-form>
            <p class="muted">{{ branchStepSub(panelBranchStep) }}</p>
            <p class="muted">{{ t('attendance.flows.branch.stepHint') }}</p>
          </div>

          <!-- 单条分支 -->
          <div v-else-if="panelBranch">
            <h3>{{ t('attendance.flows.branch.settingsTitle') }}</h3>
            <el-form label-position="top">
              <div class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('basic')">
                  <span>{{ t('attendance.flows.section.basic') }}</span>
                  <component
                    :is="openSection === 'basic' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'basic'" class="section-body">
                  <el-form-item :label="t('attendance.flows.branch.name')">
                    <el-input v-model="panelBranch.branch.name" @input="markDirty" />
                  </el-form-item>
                  <el-form-item
                    v-if="panelBranch.step.kind === 'ROUTE'"
                    :label="t('attendance.flows.branch.routeTarget')"
                  >
                    <el-select
                      v-model="panelBranch.branch.targetStepId"
                      :placeholder="t('attendance.flows.branch.routeTargetPlaceholder')"
                      style="width: 100%"
                      @change="markDirty"
                    >
                      <el-option
                        v-for="o in routeTargetOptions(panelBranch.step)"
                        :key="o.value"
                        :value="o.value"
                        :label="o.label"
                      />
                    </el-select>
                    <span class="muted">{{ t('attendance.flows.branch.routeTargetHint') }}</span>
                  </el-form-item>
                </div>
              </div>
              <div
                v-if="['CONDITION', 'INCLUSIVE', 'ROUTE'].includes(panelBranch.step.kind)"
                class="panel-section"
              >
                <button type="button" class="section-head" @click="toggleSection('conditions')">
                  <span>{{ t('attendance.flows.section.conditions') }}</span>
                  <component
                    :is="openSection === 'conditions' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'conditions'" class="section-body">
                  <div class="cond-title">{{ t('attendance.flows.branch.conditionTitle') }}</div>
                  <FlowConditionEditor
                    :groups="panelBranch.branch.groups ?? []"
                    :field-options="conditionFieldOptions"
                    :sub-type-options="subTypeOptionsFor"
                    :default-field="defaultField"
                    :readonly="readOnly"
                    @change="markDirty"
                  />
                </div>
              </div>
              <p v-if="panelBranch.step.kind === 'PARALLEL'" class="muted">
                {{ t('attendance.flows.branch.parallelHint') }}
              </p>
              <p v-if="panelBranch.step.kind === 'INCLUSIVE'" class="muted">
                {{ t('attendance.flows.branch.inclusiveHint') }}
              </p>
            </el-form>
          </div>

          <!-- 普通节点 -->
          <div v-else-if="panelNode">
            <h3>{{ t('attendance.flows.nodeSettingsTitle', { kind: kindLabel(panelNode.kind) }) }}</h3>
            <el-form label-position="top">
              <div class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('basic')">
                  <span>{{ t('attendance.flows.section.basic') }}</span>
                  <component
                    :is="openSection === 'basic' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'basic'" class="section-body">
                  <el-form-item :label="t('attendance.flows.node.name')">
                    <el-input v-model="panelNode.name" @input="markDirty" />
                  </el-form-item>
                </div>
              </div>

              <template v-if="panelNode.kind === 'APPROVER' || panelNode.kind === 'HANDLER'">
                <div class="panel-section">
                  <button type="button" class="section-head" @click="toggleSection('approver')">
                    <span>{{ t('attendance.flows.section.approver') }}</span>
                    <component
                      :is="openSection === 'approver' ? ChevronDown : ChevronRight"
                      class="section-chevron"
                      aria-hidden="true"
                    />
                  </button>
                  <div v-show="openSection === 'approver'" class="section-body">
                    <el-form-item :label="t('attendance.flows.node.approverType')">
                      <el-select
                        v-model="panelNode.ruleType"
                        style="width: 100%"
                        @change="onRuleTypeChange(panelNode)"
                      >
                        <el-option
                          v-for="r in RULE_TYPES"
                          :key="r"
                          :value="r"
                          :label="t(`attendance.flows.ruleType.${r}`)"
                        />
                      </el-select>
                    </el-form-item>
                    <el-form-item v-if="panelNode.ruleType === 'ROLE'" :label="t('attendance.flows.node.role')">
                      <el-select v-model="panelNode.role" style="width: 100%" @change="markDirty">
                        <el-option
                          v-for="r in ROLE_VALUES"
                          :key="r"
                          :value="r"
                          :label="t(`attendance.flows.role.${r}`)"
                        />
                      </el-select>
                    </el-form-item>
                    <el-form-item
                      v-if="['SPECIFIC_USER', 'ANY_ONE', 'ALL'].includes(panelNode.ruleType ?? '')"
                      :label="
                        panelNode.ruleType === 'SPECIFIC_USER'
                          ? t('attendance.flows.node.specificUsers')
                          : t('attendance.flows.node.userList')
                      "
                    >
                      <el-select
                        v-model="panelNode.userIds"
                        multiple
                        filterable
                        style="width: 100%"
                        @change="markDirty"
                      >
                        <el-option
                          v-for="u in userOptions"
                          :key="u.value"
                          :value="u.value"
                          :label="u.label"
                        />
                      </el-select>
                    </el-form-item>
                    <el-form-item
                      v-if="panelNode.ruleType === 'MULTI_LEVEL_MANAGER'"
                      :label="t('attendance.flows.node.managerLevels')"
                    >
                      <el-input-number
                        v-model="panelNode.deptLevel"
                        :min="1"
                        :max="20"
                        @change="markDirty"
                      />
                      <el-checkbox
                        v-model="panelNode.deptLevelSkipSame"
                        style="margin-left: 12px"
                        @change="markDirty"
                      >
                        {{ t('attendance.flows.node.skipSameLevel') }}
                      </el-checkbox>
                    </el-form-item>
                    <el-form-item
                      v-if="panelNode.ruleType === 'FROM_VARIABLE'"
                      :label="t('attendance.flows.node.variableName')"
                    >
                      <el-input
                        v-model="panelNode.variableName"
                        :placeholder="t('attendance.flows.node.variablePlaceholder')"
                        @input="markDirty"
                      />
                    </el-form-item>
                    <el-form-item
                      v-if="panelNode.ruleType === 'FORM_FIELD'"
                      :label="t('attendance.flows.node.formField')"
                    >
                      <el-input
                        v-model="panelNode.formField"
                        :placeholder="t('attendance.flows.node.formFieldPlaceholder')"
                        @input="markDirty"
                      />
                    </el-form-item>
                    <p
                      v-if="
                        panelNode.ruleType &&
                        ['DEPT_MANAGER', 'DIRECT_MANAGER', 'DEPT_CONTACT', 'SELF', 'SELF_SELECT', 'THIRD_PARTY'].includes(
                          panelNode.ruleType,
                        )
                      "
                      class="muted"
                    >
                      {{ t(`attendance.flows.node.ruleHint.${panelNode.ruleType}`) }}
                    </p>
                  </div>
                </div>

                <div class="panel-section">
                  <button type="button" class="section-head" @click="toggleSection('mode')">
                    <span>{{ t('attendance.flows.section.mode') }}</span>
                    <component
                      :is="openSection === 'mode' ? ChevronDown : ChevronRight"
                      class="section-chevron"
                      aria-hidden="true"
                    />
                  </button>
                  <div v-show="openSection === 'mode'" class="section-body">
                    <el-form-item :label="t('attendance.flows.node.multiModeLabel')">
                      <el-radio-group v-model="panelNode.multiMode" @change="markDirty">
                        <el-radio-button value="ANY">{{ t('attendance.flows.multiMode.ANY') }}</el-radio-button>
                        <el-radio-button value="ALL">{{ t('attendance.flows.multiMode.ALL') }}</el-radio-button>
                        <el-radio-button value="RATIO">{{ t('attendance.flows.multiMode.RATIO') }}</el-radio-button>
                        <el-radio-button value="COUNT">{{ t('attendance.flows.multiMode.COUNT') }}</el-radio-button>
                        <el-radio-button v-if="panelNode.kind === 'HANDLER'" value="SEQUENTIAL">
                          {{ t('attendance.flows.multiMode.SEQUENTIAL') }}
                        </el-radio-button>
                      </el-radio-group>
                    </el-form-item>
                    <el-form-item
                      v-if="panelNode.multiMode === 'RATIO'"
                      :label="t('attendance.flows.node.ratioLabel')"
                    >
                      <el-input-number
                        v-model="panelNode.ratioValue"
                        :min="1"
                        :max="100"
                        @change="markDirty"
                      />
                      <span class="muted">%</span>
                    </el-form-item>
                    <el-form-item
                      v-if="panelNode.multiMode === 'COUNT'"
                      :label="t('attendance.flows.node.countLabel')"
                    >
                      <el-input-number v-model="panelNode.countValue" :min="1" @change="markDirty" />
                      <span class="muted">{{ t('attendance.peopleUnit') }}</span>
                    </el-form-item>
                    <el-form-item
                      v-if="panelNode.kind === 'APPROVER'"
                      :label="t('attendance.flows.node.approvalTypeLabel')"
                    >
                      <el-radio-group v-model="panelNode.approvalType" @change="markDirty">
                        <el-radio-button value="MANUAL">
                          {{ t('attendance.flows.approvalType.MANUAL') }}
                        </el-radio-button>
                        <el-radio-button value="AUTO_PASS">
                          {{ t('attendance.flows.approvalType.AUTO_PASS') }}
                        </el-radio-button>
                        <el-radio-button value="AUTO_REJECT">
                          {{ t('attendance.flows.approvalType.AUTO_REJECT') }}
                        </el-radio-button>
                      </el-radio-group>
                      <span class="muted">{{ t('attendance.flows.node.approvalTypeHint') }}</span>
                    </el-form-item>
                    <el-form-item :label="t('attendance.flows.node.emptyHandlerLabel')">
                      <el-select v-model="panelNode.emptyHandler" style="width: 100%" @change="markDirty">
                        <el-option value="SKIP" :label="t('attendance.flows.emptyHandler.SKIP')" />
                        <el-option value="TO_ADMIN" :label="t('attendance.flows.emptyHandler.TO_ADMIN')" />
                      </el-select>
                    </el-form-item>
                    <el-form-item>
                      <el-checkbox v-model="panelNode.allowEmptySubmit" @change="markDirty">
                        {{ t('attendance.flows.node.allowEmptySubmit') }}
                      </el-checkbox>
                    </el-form-item>
                    <p v-if="panelNode.kind === 'HANDLER'" class="muted">
                      {{ t('attendance.flows.node.handlerHint') }}
                    </p>
                  </div>
                </div>

                <div class="panel-section">
                  <button type="button" class="section-head" @click="toggleSection('condMode')">
                    <span>{{ t('attendance.flows.section.conditionMode') }}</span>
                    <component
                      :is="openSection === 'condMode' ? ChevronDown : ChevronRight"
                      class="section-chevron"
                      aria-hidden="true"
                    />
                  </button>
                  <div v-show="openSection === 'condMode'" class="section-body">
                    <el-form-item :label="t('attendance.flows.node.conditionModeLabel')">
                      <el-select v-model="panelNode.conditionMode" style="width: 100%" @change="markDirty">
                        <el-option value="FIXED" :label="t('attendance.flows.conditionMode.FIXED')" />
                        <el-option value="CONDITION" :label="t('attendance.flows.conditionMode.CONDITION')" />
                        <el-option
                          value="MULTI_CONDITION"
                          :label="t('attendance.flows.conditionMode.MULTI_CONDITION')"
                        />
                      </el-select>
                    </el-form-item>
                    <template v-if="panelNode.conditionMode !== 'FIXED'">
                      <div
                        v-for="(ca, cai) in panelNode.conditionApprovers ?? []"
                        :key="cai"
                        class="cond-approver"
                      >
                        <div class="cond-approver-head">
                          <strong>
                            {{ t('attendance.flows.node.conditionApproverTitle', { index: cai + 1 }) }}
                          </strong>
                          <span style="flex: 1" />
                          <el-button
                            v-if="!readOnly"
                            size="small"
                            type="danger"
                            plain
                            @click="removeConditionApprover(panelNode, cai)"
                          >
                            {{ t('common.delete') }}
                          </el-button>
                        </div>
                        <div class="cond-title">{{ t('attendance.flows.node.conditionApproverIntro') }}</div>
                        <FlowConditionEditor
                          :groups="ca.groups ?? []"
                          :field-options="conditionFieldOptions"
                          :sub-type-options="subTypeOptionsFor"
                          :default-field="defaultField"
                          :readonly="readOnly"
                          @change="markDirty"
                        />
                        <template v-if="ca.step">
                          <el-form-item
                            :label="t('attendance.flows.node.conditionApproverType')"
                            style="margin-top: 12px"
                          >
                            <el-select v-model="ca.step.ruleType" style="width: 100%" @change="markDirty">
                              <el-option
                                v-for="r in RULE_TYPES"
                                :key="r"
                                :value="r"
                                :label="t(`attendance.flows.ruleType.${r}`)"
                              />
                            </el-select>
                          </el-form-item>
                          <el-form-item v-if="ca.step.ruleType === 'ROLE'" :label="t('attendance.flows.node.role')">
                            <el-select v-model="ca.step.role" style="width: 100%" @change="markDirty">
                              <el-option
                                v-for="r in ROLE_VALUES"
                                :key="r"
                                :value="r"
                                :label="t(`attendance.flows.role.${r}`)"
                              />
                            </el-select>
                          </el-form-item>
                          <el-form-item
                            v-if="['SPECIFIC_USER', 'ANY_ONE', 'ALL'].includes(ca.step.ruleType ?? '')"
                            :label="t('attendance.flows.node.userList')"
                          >
                            <el-select
                              v-model="ca.step.userIds"
                              multiple
                              filterable
                              style="width: 100%"
                              @change="markDirty"
                            >
                              <el-option
                                v-for="u in userOptions"
                                :key="u.value"
                                :value="u.value"
                                :label="u.label"
                              />
                            </el-select>
                          </el-form-item>
                          <el-form-item :label="t('attendance.flows.node.multiModeLabel')">
                            <el-select v-model="ca.step.multiMode" style="width: 100%" @change="markDirty">
                              <el-option value="ANY" :label="t('attendance.flows.multiMode.ANY')" />
                              <el-option value="ALL" :label="t('attendance.flows.multiMode.ALL')" />
                              <el-option value="RATIO" :label="t('attendance.flows.multiMode.RATIO')" />
                              <el-option value="COUNT" :label="t('attendance.flows.multiMode.COUNT')" />
                            </el-select>
                          </el-form-item>
                        </template>
                      </div>
                      <el-button v-if="!readOnly" size="small" @click="addConditionApprover(panelNode)">
                        + {{ t('attendance.flows.node.addConditionApprover') }}
                      </el-button>
                      <p class="muted">{{ t('attendance.flows.node.conditionApproverHint') }}</p>
                    </template>
                  </div>
                </div>

                <div class="panel-section">
                  <button type="button" class="section-head" @click="toggleSection('fields')">
                    <span>{{ t('attendance.flows.section.fields') }}</span>
                    <component
                      :is="openSection === 'fields' ? ChevronDown : ChevronRight"
                      class="section-chevron"
                      aria-hidden="true"
                    />
                  </button>
                  <div v-show="openSection === 'fields'" class="section-body">
                    <FlowFieldPermissions
                      v-if="panelNode.fieldPermissions"
                      :list="panelNode.fieldPermissions"
                      :intro="t('attendance.flows.fieldPerm.introNode')"
                      :readonly="readOnly"
                      @change="markDirty"
                    />
                  </div>
                </div>

                <template v-if="panelNode.kind === 'APPROVER' && panelNode.buttons">
                  <div class="panel-section">
                    <button type="button" class="section-head" @click="toggleSection('buttons')">
                      <span>{{ t('attendance.flows.section.buttons') }}</span>
                      <component
                        :is="openSection === 'buttons' ? ChevronDown : ChevronRight"
                        class="section-chevron"
                        aria-hidden="true"
                      />
                    </button>
                    <div v-show="openSection === 'buttons'" class="section-body">
                      <el-form-item>
                        <el-checkbox v-model="panelNode.buttons.approveOpinionRequired" @change="markDirty">
                          {{ t('attendance.flows.buttons.approveOpinionRequired') }}
                        </el-checkbox>
                      </el-form-item>
                      <el-form-item>
                        <el-checkbox v-model="panelNode.buttons.rejectOpinionRequired" @change="markDirty">
                          {{ t('attendance.flows.buttons.rejectOpinionRequired') }}
                        </el-checkbox>
                      </el-form-item>
                      <el-form-item>
                        <el-checkbox v-model="panelNode.buttons.allowDraft" @change="markDirty">
                          {{ t('attendance.flows.buttons.allowDraft') }}
                        </el-checkbox>
                      </el-form-item>
                      <el-form-item>
                        <el-checkbox v-model="panelNode.buttons.allowTransfer" @change="markDirty">
                          {{ t('attendance.flows.buttons.allowTransfer') }}
                        </el-checkbox>
                      </el-form-item>
                      <el-form-item>
                        <el-checkbox v-model="panelNode.buttons.allowAddSign" @change="markDirty">
                          {{ t('attendance.flows.buttons.allowAddSign') }}
                        </el-checkbox>
                      </el-form-item>
                      <el-form-item
                        v-if="panelNode.buttons.allowAddSign"
                        :label="t('attendance.flows.buttons.addSignCap')"
                      >
                        <el-input-number
                          v-model="panelNode.buttons.addSignCap"
                          :min="1"
                          @change="markDirty"
                        />
                      </el-form-item>
                    </div>
                  </div>
                  <div v-if="panelNode.rejectConfig" class="panel-section">
                    <button type="button" class="section-head" @click="toggleSection('reject')">
                      <span>{{ t('attendance.flows.section.reject') }}</span>
                      <component
                        :is="openSection === 'reject' ? ChevronDown : ChevronRight"
                        class="section-chevron"
                        aria-hidden="true"
                      />
                    </button>
                    <div v-show="openSection === 'reject'" class="section-body">
                      <el-form-item>
                        <el-checkbox v-model="panelNode.rejectConfig.allowResubmit" @change="markDirty">
                          {{ t('attendance.flows.reject.allowResubmit') }}
                        </el-checkbox>
                      </el-form-item>
                      <el-form-item :label="t('attendance.flows.reject.rollbackTo')">
                        <el-select
                          v-model="panelNode.rejectConfig.rollbackNodeCode"
                          clearable
                          :placeholder="t('attendance.flows.reject.rollbackPlaceholder')"
                          style="width: 100%"
                          @change="markDirty"
                        >
                          <el-option
                            v-for="o in allTaskNodeOptions(panelNode)"
                            :key="o.value"
                            :value="o.value"
                            :label="o.label"
                          />
                        </el-select>
                      </el-form-item>
                    </div>
                  </div>
                </template>

                <div v-if="panelNode.advanced" class="panel-section">
                  <button type="button" class="section-head" @click="toggleSection('advanced')">
                    <span>{{ t('attendance.flows.section.advanced') }}</span>
                    <component
                      :is="openSection === 'advanced' ? ChevronDown : ChevronRight"
                      class="section-chevron"
                      aria-hidden="true"
                    />
                  </button>
                  <div v-show="openSection === 'advanced'" class="section-body">
                    <el-form-item>
                      <el-checkbox v-model="panelNode.advanced.allowTransfer" @change="markDirty">
                        {{ t('attendance.flows.buttons.allowTransfer') }}
                      </el-checkbox>
                    </el-form-item>
                    <el-form-item>
                      <el-checkbox v-model="panelNode.advanced.allowAddSign" @change="markDirty">
                        {{ t('attendance.flows.buttons.allowAddSign') }}
                      </el-checkbox>
                    </el-form-item>
                    <el-form-item
                      v-if="panelNode.advanced.allowAddSign"
                      :label="t('attendance.flows.buttons.addSignCap')"
                    >
                      <el-input-number
                        v-model="panelNode.advanced.addSignCap"
                        :min="1"
                        @change="markDirty"
                      />
                    </el-form-item>
                    <el-form-item>
                      <el-checkbox v-model="panelNode.advanced.allowReturn" @change="markDirty">
                        {{ t('attendance.flows.advanced.allowReturn') }}
                      </el-checkbox>
                    </el-form-item>
                    <el-form-item>
                      <el-checkbox v-model="panelNode.advanced.allowComment" @change="markDirty">
                        {{ t('attendance.flows.advanced.allowComment') }}
                      </el-checkbox>
                    </el-form-item>
                    <el-form-item>
                      <el-checkbox v-model="panelNode.advanced.allowRecall" @change="markDirty">
                        {{ t('attendance.flows.advanced.allowRecall') }}
                      </el-checkbox>
                    </el-form-item>
                    <template v-if="panelNode.advanced.timeout">
                      <el-form-item>
                        <el-checkbox v-model="panelNode.advanced.timeout.enabled" @change="markDirty">
                          {{ t('attendance.flows.advanced.timeoutEnabled') }}
                        </el-checkbox>
                      </el-form-item>
                      <template v-if="panelNode.advanced.timeout.enabled">
                        <el-form-item :label="t('attendance.flows.advanced.timeoutDuration')">
                          <el-input-number
                            v-model="panelNode.advanced.timeout.duration"
                            :min="0"
                            style="width: 120px"
                            @change="markDirty"
                          />
                          <el-select
                            v-model="panelNode.advanced.timeout.unit"
                            style="width: 120px; margin-left: 8px"
                            @change="markDirty"
                          >
                            <el-option
                              v-for="u in ['WORKDAY', 'NATURAL_DAY', 'HOUR', 'MINUTE']"
                              :key="u"
                              :value="u"
                              :label="t(`attendance.flows.advanced.timeoutUnit.${u}`)"
                            />
                          </el-select>
                        </el-form-item>
                        <el-form-item :label="t('attendance.flows.advanced.timeoutActionLabel')">
                          <el-select
                            v-model="panelNode.advanced.timeout.action"
                            style="width: 100%"
                            @change="markDirty"
                          >
                            <el-option
                              v-for="a in ['REMIND', 'AUTO_PASS', 'AUTO_REJECT', 'AUTO_TRANSFER', 'JUMP']"
                              :key="a"
                              :value="a"
                              :label="t(`attendance.flows.advanced.timeoutAction.${a}`)"
                            />
                          </el-select>
                        </el-form-item>
                        <el-form-item
                          v-if="panelNode.advanced.timeout.action === 'REMIND'"
                          :label="t('attendance.flows.advanced.remindCount')"
                        >
                          <el-input-number
                            v-model="panelNode.advanced.timeout.remindCount"
                            :min="1"
                            :max="10"
                            @change="markDirty"
                          />
                        </el-form-item>
                        <el-form-item
                          v-if="panelNode.advanced.timeout.action === 'REMIND'"
                          :label="t('attendance.flows.advanced.remindInterval')"
                        >
                          <el-input-number
                            v-model="panelNode.advanced.timeout.remindIntervalMinutes"
                            :min="1"
                            @change="markDirty"
                          />
                        </el-form-item>
                        <el-form-item
                          v-if="panelNode.advanced.timeout.action === 'JUMP'"
                          :label="t('attendance.flows.advanced.jumpTo')"
                        >
                          <el-select
                            v-model="panelNode.advanced.timeout.jumpNodeCode"
                            clearable
                            :placeholder="t('attendance.flows.advanced.jumpPlaceholder')"
                            style="width: 100%"
                            @change="markDirty"
                          >
                            <el-option
                              v-for="o in allTaskNodeOptions(panelNode)"
                              :key="o.value"
                              :value="o.value"
                              :label="o.label"
                            />
                          </el-select>
                        </el-form-item>
                      </template>
                    </template>
                  </div>
                </div>
              </template>

              <!-- 抄送 -->
              <div v-else-if="panelNode.kind === 'CC'" class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('cc')">
                  <span>{{ t('attendance.flows.section.cc') }}</span>
                  <component
                    :is="openSection === 'cc' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'cc'" class="section-body">
                  <el-form-item :label="t('attendance.flows.cc.users')">
                    <el-select
                      v-model="panelNode.userIds"
                      multiple
                      filterable
                      style="width: 100%"
                      @change="markDirty"
                    >
                      <el-option
                        v-for="u in userOptions"
                        :key="u.value"
                        :value="u.value"
                        :label="u.label"
                      />
                    </el-select>
                  </el-form-item>
                  <el-form-item :label="t('attendance.flows.cc.stageLabel')">
                    <el-select v-model="panelNode.ccStage" style="width: 100%" @change="markDirty">
                      <el-option value="START" :label="t('attendance.flows.cc.stage.START')" />
                      <el-option value="NODE" :label="t('attendance.flows.cc.stage.NODE')" />
                      <el-option value="END" :label="t('attendance.flows.cc.stage.END')" />
                    </el-select>
                  </el-form-item>
                  <p class="muted">{{ t('attendance.flows.cc.hint') }}</p>
                </div>
              </div>

              <!-- 消息 / 邮件 -->
              <div
                v-else-if="(panelNode.kind === 'MESSAGE' || panelNode.kind === 'EMAIL') && panelRecipients"
                class="panel-section"
              >
                <button type="button" class="section-head" @click="toggleSection('notify')">
                  <span>
                    {{
                      panelNode.kind === 'MESSAGE'
                        ? t('attendance.flows.section.notifyMessage')
                        : t('attendance.flows.section.notifyEmail')
                    }}
                  </span>
                  <component
                    :is="openSection === 'notify' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'notify'" class="section-body">
                  <el-form-item :label="t('attendance.flows.notify.recipientsType')">
                    <el-select
                      v-model="panelRecipients.recipientsType"
                      style="width: 100%"
                      @change="markDirty"
                    >
                      <el-option value="USER" :label="t('attendance.flows.notify.recipientsTypeOpt.USER')" />
                      <el-option value="ROLE" :label="t('attendance.flows.notify.recipientsTypeOpt.ROLE')" />
                      <el-option value="FIELD" :label="t('attendance.flows.notify.recipientsTypeOpt.FIELD')" />
                    </el-select>
                  </el-form-item>
                  <el-form-item
                    v-if="panelRecipients.recipientsType === 'USER'"
                    :label="t('attendance.flows.notify.recipients')"
                  >
                    <el-select
                      v-model="panelRecipients.userIds"
                      multiple
                      filterable
                      style="width: 100%"
                      @change="markDirty"
                    >
                      <el-option
                        v-for="u in userOptions"
                        :key="u.value"
                        :value="u.value"
                        :label="u.label"
                      />
                    </el-select>
                  </el-form-item>
                  <el-form-item
                    v-if="panelRecipients.recipientsType === 'ROLE'"
                    :label="t('attendance.flows.node.role')"
                  >
                    <el-select v-model="panelRecipients.role" style="width: 100%" @change="markDirty">
                      <el-option
                        v-for="r in ROLE_VALUES"
                        :key="r"
                        :value="r"
                        :label="t(`attendance.flows.role.${r}`)"
                      />
                    </el-select>
                  </el-form-item>
                  <el-form-item
                    v-if="panelRecipients.recipientsType === 'FIELD'"
                    :label="t('attendance.flows.notify.formField')"
                  >
                    <el-input
                      v-model="panelRecipients.field"
                      :placeholder="t('attendance.flows.notify.formFieldPlaceholder')"
                      @input="markDirty"
                    />
                  </el-form-item>
                  <el-form-item
                    v-if="panelNode.kind === 'EMAIL' && panelEmail"
                    :label="t('attendance.flows.notify.emailSubject')"
                  >
                    <el-input
                      v-model="panelEmail.subject"
                      :placeholder="t('attendance.flows.notify.emailSubjectPlaceholder')"
                      @input="markDirty"
                    />
                  </el-form-item>
                  <el-form-item
                    :label="
                      panelNode.kind === 'EMAIL'
                        ? t('attendance.flows.notify.emailContent')
                        : t('attendance.flows.notify.messageContent')
                    "
                  >
                    <el-input
                      v-if="panelNode.kind === 'EMAIL' && panelEmail"
                      v-model="panelEmail.content"
                      type="textarea"
                      :rows="3"
                      :placeholder="t('attendance.flows.notify.contentPlaceholder')"
                      @input="markDirty"
                    />
                    <el-input
                      v-else-if="panelMessage"
                      v-model="panelMessage.content"
                      type="textarea"
                      :rows="3"
                      :placeholder="t('attendance.flows.notify.contentPlaceholder')"
                      @input="markDirty"
                    />
                  </el-form-item>
                  <el-form-item
                    v-if="panelNode.kind === 'MESSAGE' && panelMessage"
                    :label="t('attendance.flows.notify.triggerStage')"
                  >
                    <el-select v-model="panelMessage.triggerStage" style="width: 100%" @change="markDirty">
                      <el-option value="NODE" :label="t('attendance.flows.notify.triggerStageOpt.NODE')" />
                      <el-option value="START" :label="t('attendance.flows.notify.triggerStageOpt.START')" />
                      <el-option value="END" :label="t('attendance.flows.notify.triggerStageOpt.END')" />
                    </el-select>
                  </el-form-item>
                  <p v-if="panelNode.kind === 'EMAIL'" class="muted">
                    {{ t('attendance.flows.notify.emailHint') }}
                  </p>
                </div>
              </div>

              <!-- 卡片 -->
              <div v-else-if="panelNode.kind === 'CARD' && panelCard" class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('card')">
                  <span>{{ t('attendance.flows.section.card') }}</span>
                  <component
                    :is="openSection === 'card' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'card'" class="section-body">
                  <el-form-item :label="t('attendance.flows.card.action')">
                    <el-select v-model="panelCard.action" style="width: 100%" @change="markDirty">
                      <el-option value="SEND" :label="t('attendance.flows.card.actionOpt.SEND')" />
                      <el-option value="UPDATE" :label="t('attendance.flows.card.actionOpt.UPDATE')" />
                    </el-select>
                  </el-form-item>
                  <el-form-item :label="t('attendance.flows.card.group')">
                    <el-input
                      v-model="panelCard.group"
                      :placeholder="t('attendance.flows.card.groupPlaceholder')"
                      @input="markDirty"
                    />
                  </el-form-item>
                  <el-form-item :label="t('attendance.flows.card.title')">
                    <el-input
                      v-model="panelCard.title"
                      :placeholder="t('attendance.flows.card.titlePlaceholder')"
                      @input="markDirty"
                    />
                  </el-form-item>
                  <el-form-item :label="t('attendance.flows.card.content')">
                    <el-input
                      v-model="panelCard.content"
                      type="textarea"
                      :rows="3"
                      :placeholder="t('attendance.flows.card.contentPlaceholder')"
                      @input="markDirty"
                    />
                  </el-form-item>
                  <el-form-item v-if="panelCard.action === 'UPDATE'" :label="t('attendance.flows.card.cardId')">
                    <el-input-number
                      v-model="panelCard.cardId"
                      :min="1"
                      :placeholder="t('attendance.flows.card.cardIdPlaceholder')"
                      @change="markDirty"
                    />
                  </el-form-item>
                </div>
              </div>

              <!-- 数据 -->
              <div v-else-if="panelNode.kind === 'DATA' && panelData" class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('data')">
                  <span>{{ t('attendance.flows.section.data') }}</span>
                  <component
                    :is="openSection === 'data' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'data'" class="section-body">
                  <el-form-item :label="t('attendance.flows.data.operation')">
                    <el-select v-model="panelData.operation" style="width: 100%" @change="markDirty">
                      <el-option
                        v-for="op in ['CREATE', 'UPDATE', 'GET_ONE', 'GET_MANY', 'DELETE']"
                        :key="op"
                        :value="op"
                        :label="t(`attendance.flows.data.operationOpt.${op}`)"
                      />
                    </el-select>
                  </el-form-item>
                  <el-form-item
                    v-if="['UPDATE', 'DELETE', 'GET_ONE'].includes(panelData.operation)"
                    :label="t('attendance.flows.data.recordId')"
                  >
                    <el-input-number v-model="panelData.recordId" :min="1" @change="markDirty" />
                  </el-form-item>
                  <el-form-item
                    v-if="['CREATE', 'UPDATE'].includes(panelData.operation)"
                    :label="t('attendance.flows.data.fields')"
                  >
                    <FlowKvEditor
                      :model="panelData.fields"
                      :key-placeholder="t('attendance.flows.data.fieldNamePlaceholder')"
                      :value-placeholder="t('attendance.flows.data.valuePlaceholder')"
                      :add-label="t('attendance.flows.data.addField')"
                      :readonly="readOnly"
                      @change="markDirty"
                    />
                  </el-form-item>
                  <el-form-item
                    v-if="['UPDATE', 'GET_ONE', 'GET_MANY'].includes(panelData.operation)"
                    :label="t('attendance.flows.data.targetField')"
                  >
                    <el-input
                      v-model="panelData.targetField"
                      :placeholder="t('attendance.flows.data.targetFieldPlaceholder')"
                      @input="markDirty"
                    />
                  </el-form-item>
                </div>
              </div>

              <!-- 脚本 -->
              <div v-else-if="panelNode.kind === 'SCRIPT' && panelNode.script" class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('script')">
                  <span>{{ t('attendance.flows.section.script') }}</span>
                  <component
                    :is="openSection === 'script' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'script'" class="section-body">
                  <el-form-item :label="t('attendance.flows.script.label')">
                    <el-input
                      v-model="panelNode.script.script"
                      type="textarea"
                      :rows="8"
                      :placeholder="t('attendance.flows.script.placeholder')"
                      @input="markDirty"
                    />
                    <span class="muted">{{ t('attendance.flows.script.hint') }}</span>
                  </el-form-item>
                  <el-form-item :label="t('attendance.flows.script.inputs')">
                    <el-input
                      :model-value="(panelNode.script.inputs ?? []).join(', ')"
                      :placeholder="t('attendance.flows.script.inputsPlaceholder')"
                      @change="
                        (v: string) => {
                          if (panelNode?.script) panelNode.script.inputs = parseCsv(v);
                          markDirty();
                        }
                      "
                    />
                  </el-form-item>
                  <el-form-item :label="t('attendance.flows.script.outputs')">
                    <el-input
                      :model-value="(panelNode.script.outputs ?? []).join(', ')"
                      :placeholder="t('attendance.flows.script.outputsPlaceholder')"
                      @change="
                        (v: string) => {
                          if (panelNode?.script) panelNode.script.outputs = parseCsv(v);
                          markDirty();
                        }
                      "
                    />
                  </el-form-item>
                  <template v-if="!readOnly">
                    <el-form-item :label="t('attendance.flows.script.testInput')">
                      <el-input
                        v-model="scriptTestInput"
                        type="textarea"
                        :rows="2"
                        :placeholder="t('attendance.flows.script.testInputPlaceholder')"
                      />
                    </el-form-item>
                    <el-form-item>
                      <el-button size="small" :loading="scriptTesting" @click="runScriptTest">
                        <Play class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
                        {{ t('attendance.flows.script.testRun') }}
                      </el-button>
                      <span class="muted">{{ t('attendance.flows.script.testHint') }}</span>
                    </el-form-item>
                    <p v-if="scriptTestResult" class="script-result">{{ scriptTestResult }}</p>
                  </template>
                </div>
              </div>

              <!-- 子流程 -->
              <div v-else-if="panelNode.kind === 'SUBFLOW' && panelSubflow" class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('subflow')">
                  <span>{{ t('attendance.flows.section.subflow') }}</span>
                  <component
                    :is="openSection === 'subflow' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'subflow'" class="section-body">
                  <el-form-item :label="t('attendance.flows.subflow.target')">
                    <el-select
                      v-model="panelSubflow.targetFlowCode"
                      :placeholder="t('attendance.flows.subflow.targetPlaceholder')"
                      style="width: 100%"
                      @change="markDirty"
                    >
                      <el-option
                        v-for="o in subflowTargetOptions"
                        :key="o.value"
                        :value="o.value"
                        :label="o.label"
                      />
                    </el-select>
                  </el-form-item>
                  <el-form-item :label="t('attendance.flows.subflow.mapping')">
                    <FlowKvEditor
                      :model="panelSubflow.fieldMapping"
                      :key-placeholder="t('attendance.flows.subflow.parentVarPlaceholder')"
                      :value-placeholder="t('attendance.flows.subflow.childVarPlaceholder')"
                      :add-label="t('attendance.flows.subflow.addMapping')"
                      :readonly="readOnly"
                      @change="markDirty"
                    />
                  </el-form-item>
                  <el-form-item>
                    <el-checkbox v-model="panelSubflow.waitForChild" @change="markDirty">
                      {{ t('attendance.flows.subflow.waitForChild') }}
                    </el-checkbox>
                  </el-form-item>
                  <el-form-item>
                    <el-checkbox v-model="panelSubflow.autoSubmit" @change="markDirty">
                      {{ t('attendance.flows.subflow.autoSubmit') }}
                    </el-checkbox>
                  </el-form-item>
                  <p class="muted">{{ t('attendance.flows.subflow.hint') }}</p>
                </div>
              </div>

              <!-- 连接器 -->
              <div v-else-if="panelNode.kind === 'CONNECTOR' && panelConnector" class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('connector')">
                  <span>{{ t('attendance.flows.section.connector') }}</span>
                  <component
                    :is="openSection === 'connector' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'connector'" class="section-body">
                  <el-form-item :label="t('attendance.flows.connector.service')">
                    <el-input
                      v-model="panelConnector.service"
                      :placeholder="t('attendance.flows.connector.servicePlaceholder')"
                      @input="markDirty"
                    />
                  </el-form-item>
                  <el-form-item :label="t('attendance.flows.connector.params')">
                    <FlowKvEditor
                      :model="panelConnector.config"
                      :key-placeholder="t('attendance.flows.connector.paramNamePlaceholder')"
                      :value-placeholder="t('attendance.flows.connector.paramValuePlaceholder')"
                      :add-label="t('attendance.flows.connector.addParam')"
                      :readonly="readOnly"
                      @change="markDirty"
                    />
                  </el-form-item>
                  <p class="muted">{{ t('attendance.flows.connector.hint') }}</p>
                </div>
              </div>

              <div v-if="!readOnly" class="panel-section">
                <button type="button" class="section-head" @click="toggleSection('actions')">
                  <span>{{ t('attendance.flows.section.actions') }}</span>
                  <component
                    :is="openSection === 'actions' ? ChevronDown : ChevronRight"
                    class="section-chevron"
                    aria-hidden="true"
                  />
                </button>
                <div v-show="openSection === 'actions'" class="section-body">
                  <el-form-item>
                    <el-button type="danger" plain @click="deleteSelectedNode">
                      {{ t('attendance.flows.deleteSelectedNode') }}
                    </el-button>
                  </el-form-item>
                </div>
              </div>
            </el-form>
          </div>
        </aside>
      </div>
    </template>

    <!-- 版本历史 -->
    <el-dialog
      v-model="versionsVisible"
      :title="t('attendance.flows.versionsTitle', { name: versionsFlowName })"
      width="min(820px, calc(100% - 24px))"
    >
      <el-table :data="versions" stripe style="width: 100%">
        <el-table-column :label="t('attendance.flows.columns.version')" width="80">
          <template #default="{ row }">
            {{ row.version ? t('attendance.flows.versionValue', { version: row.version }) : '—' }}
          </template>
        </el-table-column>
        <el-table-column :label="t('common.status')" width="100">
          <template #default="{ row }">
            <el-tag :type="row.isPublish === 1 ? 'success' : row.isPublish === 9 ? 'info' : 'warning'">
              {{
                row.isPublish === 1
                  ? t('attendance.flows.published')
                  : row.isPublish === 9
                    ? t('attendance.flows.invalid')
                    : t('attendance.flows.draft')
              }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('attendance.flows.columns.versionState')" width="110">
          <template #default="{ row }">
            <el-tag :type="versionStateTagType(versionStateOf(row))">
              {{ t(`attendance.flows.versionState.${versionStateOf(row)}`) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('common.updatedAt')" width="170">
          <template #default="{ row }">{{ row.updatedAt || '—' }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" min-width="320">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button size="small" plain @click="openDesignerById(row.definitionId)">
                <component :is="readOnly ? Eye : Pencil" class="w-3.5 h-3.5 mr-1" aria-hidden="true" />
                {{ readOnly ? t('attendance.flows.view') : t('attendance.flows.editVersion') }}
              </el-button>
              <el-button
                v-if="row.isPublish !== 1"
                v-permission="'attendance:flow:write'"
                size="small"
                type="primary"
                @click="versionAction('publish', row.definitionId, row.version)"
              >
                {{ t('attendance.flows.publish') }}
              </el-button>
              <el-button
                v-if="row.isPublish === 1"
                v-permission="'attendance:flow:write'"
                size="small"
                @click="versionAction('unpublish', row.definitionId, row.version)"
              >
                {{ t('attendance.flows.unpublish') }}
              </el-button>
              <el-button
                v-if="versionStateOf(row) === 'ENABLED'"
                v-permission="'attendance:flow:write'"
                size="small"
                type="warning"
                @click="versionAction('disable', row.definitionId, row.version)"
              >
                {{ t('attendance.flows.disable') }}
              </el-button>
              <el-button
                v-if="versionStateOf(row) === 'DISABLED'"
                v-permission="'attendance:flow:write'"
                size="small"
                type="success"
                @click="versionAction('enable', row.definitionId, row.version)"
              >
                {{ t('attendance.flows.enable') }}
              </el-button>
              <el-button
                v-if="row.isPublish === 0"
                v-permission="'attendance:flow:write'"
                size="small"
                type="danger"
                @click="deleteDraftVersion(row)"
              >
                {{ t('attendance.flows.deleteDraft') }}
              </el-button>
            </div>
          </template>
        </el-table-column>
        <template #empty>
          <p class="muted py-6">{{ t('attendance.flows.emptyVersions') }}</p>
        </template>
      </el-table>
      <p class="muted" style="margin-top: 12px">{{ t('attendance.flows.versionsHint') }}</p>
    </el-dialog>

    <!-- 流程预览 / 测试 -->
    <el-dialog
      v-model="testVisible"
      :title="t('attendance.flows.testTitle')"
      width="min(680px, calc(100% - 24px))"
    >
      <el-form label-width="130px">
        <el-form-item :label="t('attendance.flows.testForm.days')">
          <el-input-number
            v-model="testForm.days"
            :min="0"
            :precision="1"
            :placeholder="t('attendance.flows.testForm.emptyHint')"
          />
        </el-form-item>
        <el-form-item :label="t('attendance.flows.testForm.hours')">
          <el-input-number
            v-model="testForm.hours"
            :min="0"
            :precision="1"
            :placeholder="t('attendance.flows.testForm.emptyHint')"
          />
        </el-form-item>
        <el-form-item :label="t('attendance.flows.testForm.subType')">
          <el-select
            v-model="testForm.subType"
            clearable
            :placeholder="t('attendance.flows.testForm.emptyHint')"
            style="width: 100%"
          >
            <el-option v-for="o in subTypeOptionsFor" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('attendance.flows.testForm.dept')">
          <el-input v-model="testForm.dept" :placeholder="t('attendance.flows.testForm.emptyHint')" />
        </el-form-item>
      </el-form>
      <div v-if="testResult" class="preview-result">
        <p>
          <strong>{{ testResult.flowName }}</strong>
          <el-tag
            v-if="testResult.versionState"
            :type="versionStateTagType(testResult.versionState)"
            size="small"
            style="margin-left: 8px"
          >
            {{ t(`attendance.flows.versionState.${testResult.versionState}`) }}
          </el-tag>
        </p>
        <p v-if="testResult.initiatorFieldPermissions.length" class="muted">
          {{
            t('attendance.flows.preview.initiatorFieldPerms', {
              perms: testResult.initiatorFieldPermissions.map(fieldPermLabel).join('、'),
            })
          }}
        </p>
        <div v-for="st in testResult.steps" :key="st.id" class="preview-step">
          <div class="preview-line">
            <el-tag size="small">{{ kindLabel(st.kind) }}</el-tag>
            <strong>{{ st.name }}</strong>
            <span class="muted">{{ st.ruleText || st.summary }}</span>
          </div>
          <div v-if="!st.branches.length" class="preview-handlers muted">
            {{
              t('attendance.flows.preview.handlers', {
                names: st.handlers.join('、') || '—',
              })
            }}
            <span v-if="st.multiMode"> · {{ multiModeShort(st.multiMode) }}</span>
            <span v-if="st.approvalType"> · {{ approvalTypeLabel(st.approvalType) }}</span>
          </div>
          <div v-if="st.branches.length" class="preview-branches">
            <div
              v-for="b in st.branches"
              :key="b.name"
              class="preview-branch"
              :class="{ matched: b.matched }"
            >
              <div class="preview-branch-head">
                <strong>{{ b.name }}</strong>
                <el-tag v-if="b.matched" type="success" size="small">
                  {{ t('attendance.flows.preview.matched') }}
                </el-tag>
                <el-tag v-else type="info" size="small">
                  {{ t('attendance.flows.preview.notMatched') }}
                </el-tag>
              </div>
              <div v-for="n in b.nodes" :key="n.id" class="preview-step sub">
                <div class="preview-line">
                  <el-tag size="small">{{ kindLabel(n.kind) }}</el-tag>
                  <strong>{{ n.name }}</strong>
                  <span class="muted">{{ n.ruleText || n.summary }}</span>
                </div>
                <div class="preview-handlers muted">
                  {{ t('attendance.flows.preview.handlers', { names: n.handlers.join('、') || '—' }) }}
                </div>
              </div>
            </div>
          </div>
        </div>
        <p v-if="!testResult.steps.length" class="muted">{{ t('attendance.flows.preview.noSteps') }}</p>
      </div>
      <template #footer>
        <el-button @click="testVisible = false">
          <X class="w-3.5 h-3.5 mr-1" aria-hidden="true" />{{ t('common.close') }}
        </el-button>
        <el-button type="primary" :loading="testLoading" @click="runTest">
          <Play class="w-3.5 h-3.5 mr-1" aria-hidden="true" />{{ t('attendance.flows.testForm.run') }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.flow-page {
  display: grid;
  gap: 14px;
  color: var(--bf-text-primary);
}
.row-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.row-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
.muted {
  color: var(--bf-text-muted);
  font-size: 13px;
  line-height: 1.6;
}
.flow-version {
  padding: 14px 18px 12px;
}
.flow-bar,
.flow-version-title,
.flow-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
}
.flow-bar {
  justify-content: space-between;
  gap: 12px;
}
.flow-version-title {
  gap: 7px;
}
.flow-version-title h3,
.canvas-toolbar h3,
.panel-header h3 {
  margin: 0;
  font-size: 16px;
  overflow-wrap: anywhere;
}
.flow-version-meta {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--bf-text-secondary);
}
.flow-actions {
  gap: 6px;
}
.flow-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
.version-note {
  border-top: 1px solid var(--bf-border-subtle);
  margin: 11px 0 0;
  padding-top: 9px;
  color: var(--bf-text-secondary);
  font-size: 12px;
  line-height: 1.6;
}
.warn-box {
  background: color-mix(in srgb, var(--el-color-warning) 10%, var(--bf-bg-surface));
  border: 1px solid color-mix(in srgb, var(--el-color-warning) 40%, transparent);
  color: var(--el-color-warning-dark-2, var(--bf-text-primary));
  border-radius: 10px;
  padding: 10px 14px;
  font-size: 13px;
  line-height: 1.6;
  margin: 0;
}
.designer {
  display: grid;
  gap: 14px;
  grid-template-columns: minmax(0, 1fr) minmax(300px, 36%);
  align-items: start;
}
/* 人事只读：面板控件不可交互（分组折叠与跳转按钮除外），写按钮另行隐藏 */
.designer.readonly .panel :is(.el-input, .el-select, .el-checkbox, .el-radio-group, .el-input-number, input, select, textarea) {
  pointer-events: none;
}
.designer.readonly .panel button:not(.section-head, .jump-to-canvas, .flow-settings-link) {
  pointer-events: none;
}
:global(html:has(.designer.is-expanded)) {
  overflow: hidden;
}
.designer.is-expanded {
  position: fixed;
  inset: 0;
  z-index: 1500;
  padding: clamp(8px, 1.5vw, 20px);
  background: var(--bf-bg-canvas);
  gap: 12px;
  grid-template-columns: minmax(0, 1fr) minmax(310px, 30%);
  grid-template-rows: minmax(0, 1fr);
  align-items: stretch;
}
.is-expanded .canvas-frame,
.is-expanded .panel {
  min-height: 0;
}
.is-expanded .panel {
  position: static;
  max-height: none;
}
.canvas-frame {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}
.canvas-toolbar,
.panel-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  padding: 12px 15px;
  border-bottom: 1px solid var(--bf-border-subtle);
}
.canvas-toolbar {
  flex-wrap: wrap;
  flex: none;
}
.canvas-heading,
.canvas-tools,
.zoom-controls,
.canvas-tool {
  display: flex;
  align-items: center;
}
.canvas-heading {
  gap: 9px;
}
.canvas-heading-icon {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  color: var(--bf-accent);
  background: var(--bf-accent-soft);
  border-radius: 9px;
}
.canvas-heading-icon svg {
  width: 18px;
  height: 18px;
}
.canvas-toolbar .count-warn {
  color: var(--el-color-warning);
  font-weight: 600;
}
.canvas-toolbar .count-over {
  color: var(--el-color-danger);
  font-weight: 600;
}
.canvas-tools {
  gap: 6px;
  flex-wrap: wrap;
}
.zoom-controls {
  gap: 3px;
  border: 1px solid var(--bf-border-subtle);
  border-radius: 8px;
}
.zoom-controls output {
  width: 43px;
  text-align: center;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}
.zoom-controls button,
.canvas-tool {
  height: 31px;
  border-radius: 7px;
  background: var(--bf-bg-surface);
  color: var(--bf-text-primary);
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}
.zoom-controls button {
  width: 29px;
  display: grid;
  place-items: center;
  border: 0;
  padding: 0;
}
.canvas-tool {
  gap: 4px;
  padding: 0 7px;
  border: 1px solid var(--bf-border-subtle);
  white-space: nowrap;
}
.expand-tool {
  color: var(--bf-accent);
  background: var(--bf-accent-soft);
}
.canvas-tools button:hover:not(:disabled) {
  background: var(--bf-accent-soft);
  color: var(--bf-accent);
}
.canvas-tools button:disabled {
  opacity: 0.5;
  cursor: default;
}
.canvas-tools svg {
  width: 15px;
  height: 15px;
  flex: none;
}
.canvas-viewport {
  min-height: 320px;
  max-height: min(68dvh, 760px);
  overflow: auto;
  background:
    radial-gradient(circle, var(--bf-border-subtle) 1px, transparent 1px) 0 0 / 19px 19px,
    var(--bf-bg-canvas);
}
.is-expanded .canvas-viewport {
  min-height: 0;
  max-height: none;
  flex: 1;
  overscroll-behavior: contain;
}
.canvas {
  min-width: 0;
  padding: 28px clamp(10px, 3vw, 38px) 38px;
  display: flex;
  flex-direction: column;
  align-items: center;
}
.canvas-toolbar button:focus-visible,
.node-title:focus-visible,
.canvas-viewport:focus-visible,
.panel-header :focus-visible {
  outline: 2px solid var(--bf-accent);
  outline-offset: 2px;
}
.canvas-viewport:focus-visible {
  outline-offset: -2px;
}
.jump-to-settings,
.jump-to-canvas {
  display: none;
}
.panel {
  padding: 14px;
  position: sticky;
  top: 16px;
  max-height: calc(100vh - 32px);
  overflow-y: auto;
}
.panel h3 {
  margin: 0 0 14px;
  font-size: 15px;
}
.panel-header {
  margin: -14px -14px 14px;
}
.panel-header h3 {
  margin: 0;
}
.panel-mode {
  border-radius: 999px;
  background: var(--bf-accent-soft);
  color: var(--bf-accent);
  font-size: 12px;
  padding: 3px 8px;
}
.panel-hint {
  margin: 0 0 10px;
  font-size: 13px;
  line-height: 1.65;
  color: var(--bf-text-secondary);
}
@media (max-width: 1050px) {
  .designer {
    grid-template-columns: minmax(0, 1fr);
  }
  .panel {
    position: static;
    max-height: none;
  }
  .designer:not(.is-expanded) :is(.jump-to-settings, .jump-to-canvas) {
    display: inline-flex;
  }
}
@media (max-width: 760px) {
  .designer.is-expanded {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: auto auto;
    align-content: start;
    overflow-y: auto;
  }
  .is-expanded .canvas-viewport {
    min-height: min(36dvh, 320px);
    max-height: 53dvh;
  }
  .is-expanded :is(.jump-to-settings, .jump-to-canvas) {
    display: inline-flex;
  }
}
@media (max-width: 520px) {
  .flow-version {
    padding: 12px 14px;
  }
}
/* 右侧面板折叠分组 */
.panel-section {
  border: 1px solid var(--bf-border-subtle);
  border-radius: 12px;
  margin-bottom: 12px;
  overflow: hidden;
  background: var(--bf-bg-surface);
}
.section-head {
  width: 100%;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  padding: 14px 16px;
  background: var(--bf-bg-subtle);
  border: none;
  cursor: pointer;
  font-size: 14px;
  font-weight: 600;
  color: var(--bf-text-primary);
  text-align: left;
}
.section-head:hover {
  background: var(--bf-accent-soft);
}
.section-chevron {
  width: 16px;
  height: 16px;
  color: var(--bf-text-muted);
  flex-shrink: 0;
}
.section-body {
  padding: 18px 16px 6px;
}
.section-body .el-form-item {
  margin-bottom: 18px;
}
.section-body .el-form-item:last-child {
  margin-bottom: 10px;
}
.section-body .muted {
  margin: 0 0 14px;
}
.flow-settings-section .section-head {
  color: var(--bf-accent);
}
.flow-settings-body {
  display: grid;
  gap: 8px;
  padding: 12px;
}
.flow-settings-body h4 {
  margin: 0;
  font-size: 14px;
}
.rule-intro {
  margin: -4px 0 2px;
  color: var(--bf-text-secondary);
  font-size: 12px;
  line-height: 1.6;
}
.approval-rule {
  display: grid;
  grid-template-columns: 16px minmax(0, 1fr);
  gap: 9px;
  align-items: start;
  border: 1px solid var(--bf-border-subtle);
  border-radius: 9px;
  padding: 9px;
  cursor: pointer;
}
.approval-rule:has(input:checked) {
  background: var(--bf-accent-soft);
  border-color: color-mix(in srgb, var(--bf-accent) 40%, transparent);
}
.approval-rule:has(input:focus-visible) {
  outline: 2px solid var(--bf-accent);
  outline-offset: 2px;
}
.approval-rule:has(input:disabled) {
  cursor: default;
}
.approval-rule input {
  width: 16px;
  height: 16px;
  margin: 2px 0 0;
  accent-color: var(--bf-accent);
  cursor: inherit;
}
.rule-copy {
  display: grid;
  gap: 3px;
  min-width: 0;
  overflow-wrap: anywhere;
  line-height: 1.5;
}
.rule-copy strong {
  font-size: 13px;
}
.rule-help {
  color: var(--bf-text-secondary);
  font-size: 12px;
}
/* 节点卡片 */
.flow-node {
  width: min(100%, 310px);
  min-width: 0;
  background: var(--bf-bg-surface);
  border: 1px solid var(--bf-border-subtle);
  border-radius: 12px;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  cursor: pointer;
  box-shadow: 0 2px 8px color-mix(in srgb, var(--bf-text-primary) 5%, transparent);
}
.flow-node:hover {
  border-color: color-mix(in srgb, var(--bf-accent) 45%, var(--bf-border-subtle));
}
.flow-node.selected {
  border-color: var(--bf-accent);
  box-shadow: 0 0 0 3px var(--bf-accent-soft);
}
.flow-node.small {
  width: 100%;
}
.flow-node.initiator {
  background: var(--bf-accent-soft);
}
.flow-node.end-node {
  background: var(--bf-bg-subtle);
  cursor: default;
}
.node-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}
.node-icon {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  flex: none;
  border-radius: 10px;
  color: var(--node-color);
  background: color-mix(in srgb, var(--node-color) 12%, var(--bf-bg-surface));
}
.node-icon svg {
  width: 20px;
  height: 20px;
}
.node-title {
  font: inherit;
  font-weight: 650;
  font-size: 15px;
  line-height: 1.4;
  margin-bottom: 6px;
  overflow-wrap: anywhere;
  color: var(--bf-text-primary);
}
button.node-title {
  align-self: flex-start;
  background: none;
  border: 0;
  border-radius: 4px;
  padding: 0 2px;
  text-align: left;
  cursor: pointer;
}
button.node-title:hover,
button.node-title[aria-pressed='true'] {
  color: var(--bf-accent);
}
.node-badges {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}
.node-sub {
  font-size: 12px;
  line-height: 1.6;
  color: var(--bf-text-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  overflow-wrap: anywhere;
}
/* 分支 */
.branch-block {
  width: 100%;
  min-width: 0;
  background: var(--bf-bg-surface);
  border: 1px solid var(--bf-border-subtle);
  border-radius: 14px;
  padding: 12px;
  margin: 3px 0;
}
.branch-head {
  cursor: pointer;
  padding: 8px;
  border-radius: 10px;
  display: flex;
  flex-direction: column;
}
.branch-head:hover {
  background: var(--bf-bg-subtle);
}
.branch-head.selected {
  outline: 2px solid var(--bf-accent);
  outline-offset: 2px;
}
.branch-cols {
  display: flex;
  gap: 12px;
  margin-top: 12px;
  overflow-x: auto;
  padding: 3px 3px 8px;
}
.branch-col {
  flex: 1 0 228px;
  min-width: 0;
  background: var(--bf-bg-canvas);
  border: 1px solid var(--bf-border-subtle);
  border-radius: 10px;
  padding: 12px;
}
.branch-col.selected {
  border-color: var(--bf-accent);
  box-shadow: 0 0 0 2px var(--bf-accent-soft);
}
.branch-col-head {
  cursor: pointer;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--bf-border-subtle);
}
.branch-col-top {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 6px;
}
.branch-index {
  display: grid;
  place-items: center;
  flex: none;
  min-width: 22px;
  height: 22px;
  border-radius: 7px;
  background: var(--bf-accent-soft);
  color: var(--bf-accent);
  font-size: 12px;
  font-weight: 650;
}
button.branch-name {
  flex: 1;
  min-width: 0;
  margin: 0;
  align-self: center;
}
.branch-cond {
  font-size: 12px;
  line-height: 1.65;
  color: var(--bf-text-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  overflow-wrap: anywhere;
}
.branch-chain {
  display: flex;
  flex-direction: column;
  align-items: stretch;
}
.cond-title {
  font-size: 13px;
  color: var(--bf-text-secondary);
  line-height: 1.6;
  margin: 2px 0 12px;
}
.cond-approver {
  border: 1px dashed var(--bf-border-subtle);
  border-radius: 10px;
  padding: 14px;
  margin-bottom: 14px;
}
.cond-approver-head {
  display: flex;
  align-items: center;
  margin-bottom: 8px;
}
.script-result {
  font-size: 13px;
  line-height: 1.6;
  overflow-wrap: anywhere;
  background: var(--bf-bg-subtle);
  border: 1px solid var(--bf-border-subtle);
  border-radius: 8px;
  padding: 8px 10px;
}
/* 预览 */
.preview-result {
  margin-top: 16px;
  border-top: 1px solid var(--bf-border-subtle);
  padding-top: 12px;
}
.preview-step {
  border: 1px solid var(--bf-border-subtle);
  border-radius: 10px;
  padding: 12px 14px;
  margin-bottom: 10px;
  background: var(--bf-bg-surface);
}
.preview-step.sub {
  margin: 8px 0 0;
  background: var(--bf-bg-subtle);
}
.preview-line {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
  margin-bottom: 4px;
}
.preview-handlers {
  font-size: 13px;
}
.preview-branches {
  margin-top: 10px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.preview-branch {
  border: 1px dashed var(--bf-border-subtle);
  border-radius: 8px;
  padding: 10px 12px;
}
.preview-branch.matched {
  border-color: var(--el-color-success);
  background: color-mix(in srgb, var(--el-color-success) 8%, var(--bf-bg-surface));
}
.preview-branch-head {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 4px;
}
</style>
