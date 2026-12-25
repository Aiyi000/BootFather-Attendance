<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { X } from '@lucide/vue';
import type { FlowCondition, FlowConditionGroup } from '@/types/attendance';
import { CONDITION_OPS } from './flowMeta';

/**
 * 条件组编辑（分支条件 / 条件审批人共用）：组内“且”、组间“或”，条件组可嵌套子组。
 * 扁平化渲染行与原设计器一致；直接改传入的 groups（父级对象），变更经 change 事件通知父级标脏。
 */
const props = withDefaults(
  defineProps<{
    groups: FlowConditionGroup[];
    fieldOptions: Array<{ value: string; label: string }>;
    subTypeOptions: Array<{ value: string; label: string }>;
    defaultField: string;
    readonly?: boolean;
  }>(),
  { readonly: false },
);

const emit = defineEmits<{ change: [] }>();
const { t } = useI18n();

interface GroupRow {
  type: 'group';
  group: FlowConditionGroup;
  depth: number;
  parentArr: FlowConditionGroup[];
  gi: number;
}
interface CondRow {
  type: 'cond';
  cond: FlowCondition;
  group: FlowConditionGroup;
  depth: number;
  ci: number;
}
type Row = GroupRow | CondRow;

function condRows(groups: FlowConditionGroup[], depth = 0, parentArr: FlowConditionGroup[] = groups): Row[] {
  const rows: Row[] = [];
  groups.forEach((g, gi) => {
    rows.push({ type: 'group', group: g, depth, parentArr, gi });
    (g.conditions ?? []).forEach((cond, ci) => {
      rows.push({ type: 'cond', cond, group: g, depth: depth + 1, ci });
    });
    if ((g.groups ?? []).length) rows.push(...condRows(g.groups ?? [], depth + 1, g.groups ?? []));
  });
  return rows;
}

function newGroup(): FlowConditionGroup {
  return { conditions: [{ field: props.defaultField, op: 'gt', value: '', values: [] }], groups: [] };
}

function addConditionToGroup(group: FlowConditionGroup): void {
  if (props.readonly) return;
  group.conditions = group.conditions ?? [];
  group.conditions.push({ field: props.defaultField, op: 'gt', value: '', values: [] });
  emit('change');
}
function removeCondition(group: FlowConditionGroup, ci: number): void {
  if (props.readonly) return;
  group.conditions?.splice(ci, 1);
  emit('change');
}
function addGroupTo(groups: FlowConditionGroup[]): void {
  if (props.readonly) return;
  groups.push(newGroup());
  emit('change');
}
function addSubGroup(group: FlowConditionGroup): void {
  if (props.readonly) return;
  group.groups = group.groups ?? [];
  group.groups.push(newGroup());
  emit('change');
}
function removeGroupRow(row: GroupRow): void {
  if (props.readonly) return;
  row.parentArr.splice(row.gi, 1);
  emit('change');
}
function onConditionFieldChange(c: FlowCondition): void {
  c.op = c.field === 'subType' ? 'eq' : 'gt';
  c.value = '';
  c.values = [];
  emit('change');
}
function isNumericField(f: string): boolean {
  return f === 'days' || f === 'hours';
}
function valuePlaceholder(c: FlowCondition): string {
  if (c.op === 'in' || c.op === 'notIn') return t('attendance.flows.branch.valuePlaceholderComma');
  return isNumericField(c.field)
    ? t('attendance.flows.branch.valuePlaceholderNumber')
    : t('attendance.flows.branch.valuePlaceholderText');
}
</script>

<template>
  <div>
    <template v-for="(row, ri) in condRows(groups)" :key="ri">
      <div
        v-if="row.type === 'group'"
        class="cond-group-head"
        :style="{ marginLeft: `${row.depth * 14}px` }"
      >
        <span class="cond-group-tag">{{ t('attendance.flows.branch.andTag') }}</span>
        <span style="flex: 1" />
        <el-button v-if="!readonly" size="small" @click="addConditionToGroup(row.group)">
          + {{ t('attendance.flows.branch.addCondition') }}
        </el-button>
        <el-button v-if="!readonly" size="small" @click="addSubGroup(row.group)">
          + {{ t('attendance.flows.branch.addSubGroup') }}
        </el-button>
        <el-button v-if="!readonly" size="small" type="danger" plain @click="removeGroupRow(row)">
          {{ t('attendance.flows.branch.deleteGroup') }}
        </el-button>
      </div>
      <div v-else class="cond-row" :style="{ marginLeft: `${row.depth * 14}px` }">
        <el-select v-model="row.cond.field" style="width: 128px" @change="onConditionFieldChange(row.cond)">
          <el-option v-for="f in fieldOptions" :key="f.value" :value="f.value" :label="f.label" />
        </el-select>
        <el-select v-model="row.cond.op" style="width: 118px" @change="emit('change')">
          <el-option
            v-for="op in CONDITION_OPS"
            :key="op"
            :value="op"
            :label="t(`attendance.flows.op.${op}`)"
          />
        </el-select>
        <el-select
          v-if="row.cond.field === 'subType' && !['hasValue', 'noValue'].includes(row.cond.op)"
          v-model="row.cond.value"
          :placeholder="t('attendance.flows.branch.selectTypePlaceholder')"
          style="flex: 1"
          @change="emit('change')"
        >
          <el-option v-for="o in subTypeOptions" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
        <el-input
          v-else-if="!['hasValue', 'noValue'].includes(row.cond.op)"
          v-model="row.cond.value"
          :placeholder="valuePlaceholder(row.cond)"
          style="flex: 1"
          @input="emit('change')"
        />
        <span v-else class="muted" style="flex: 1">{{ t('attendance.flows.branch.noValueNeeded') }}</span>
        <el-button v-if="!readonly" size="small" @click="removeCondition(row.group, row.ci)">
          <X class="w-3.5 h-3.5" aria-hidden="true" />
        </el-button>
      </div>
    </template>
    <el-button v-if="!readonly" size="small" @click="addGroupTo(groups)">
      + {{ t('attendance.flows.branch.addGroup') }}
    </el-button>
  </div>
</template>

<style scoped>
.cond-group-head {
  display: flex;
  gap: 6px;
  align-items: center;
  margin: 10px 0 8px;
}
.cond-group-tag {
  background: var(--bf-accent-soft);
  color: var(--bf-accent);
  border: 1px solid color-mix(in srgb, var(--bf-accent) 30%, transparent);
  border-radius: 6px;
  padding: 2px 8px;
  font-size: 12px;
  font-weight: 600;
  flex-shrink: 0;
}
.cond-row {
  display: flex;
  gap: 8px;
  margin-bottom: 10px;
  align-items: center;
  flex-wrap: wrap;
}
.muted {
  color: var(--bf-text-muted);
  font-size: 13px;
  line-height: 1.6;
}
</style>
