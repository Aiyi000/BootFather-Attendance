<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { X } from '@lucide/vue';
import type { FlowFieldPermission } from '@/types/attendance';
import { FIELD_VALUES } from './flowMeta';

/** 字段权限表（发起人 / 审批办理节点共用）：字段 + 可编辑/仅查看/隐藏。 */
const props = withDefaults(
  defineProps<{
    list: FlowFieldPermission[];
    intro: string;
    readonly?: boolean;
  }>(),
  { readonly: false },
);

const emit = defineEmits<{ change: [] }>();
const { t } = useI18n();

function addFieldPerm(): void {
  if (props.readonly) return;
  props.list.push({ field: 'durationHours', permission: 'EDIT' });
  emit('change');
}
function removeFieldPerm(index: number): void {
  if (props.readonly) return;
  props.list.splice(index, 1);
  emit('change');
}
</script>

<template>
  <div>
    <p class="muted">{{ intro }}</p>
    <div v-for="(fp, i) in list" :key="i" class="fp-row">
      <el-select
        v-model="fp.field"
        :placeholder="t('attendance.flows.fieldPerm.fieldPlaceholder')"
        style="flex: 1"
        @change="emit('change')"
      >
        <el-option
          v-for="f in FIELD_VALUES"
          :key="f"
          :value="f"
          :label="t(`attendance.flows.fieldPerm.field.${f}`)"
        />
      </el-select>
      <el-select v-model="fp.permission" style="width: 104px" @change="emit('change')">
        <el-option value="EDIT" :label="t('attendance.flows.fieldPerm.permission.EDIT')" />
        <el-option value="VIEW" :label="t('attendance.flows.fieldPerm.permission.VIEW')" />
        <el-option value="HIDDEN" :label="t('attendance.flows.fieldPerm.permission.HIDDEN')" />
      </el-select>
      <el-button v-if="!readonly" size="small" @click="removeFieldPerm(i)">
        <X class="w-3.5 h-3.5" aria-hidden="true" />
      </el-button>
    </div>
    <el-button v-if="!readonly" size="small" @click="addFieldPerm">
      + {{ t('attendance.flows.fieldPerm.add') }}
    </el-button>
  </div>
</template>

<style scoped>
.fp-row {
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
  margin: 0 0 12px;
}
</style>
