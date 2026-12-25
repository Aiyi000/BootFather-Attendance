<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus';
import { X } from '@lucide/vue';

/** 键值对编辑（数据节点字段 / 子流程映射 / 连接器参数共用），逻辑照搬原 kv* 函数。 */
const props = withDefaults(
  defineProps<{
    model: Record<string, string>;
    keyPlaceholder: string;
    valuePlaceholder: string;
    addLabel: string;
    readonly?: boolean;
  }>(),
  { readonly: false },
);

const emit = defineEmits<{ change: [] }>();
const { t } = useI18n();

function kvAdd(): void {
  if (props.readonly) return;
  let k = `field${Object.keys(props.model).length + 1}`;
  while (k in props.model) k += '_1';
  props.model[k] = '';
  emit('change');
}
function kvRemove(key: string): void {
  if (props.readonly) return;
  delete props.model[key];
  emit('change');
}
function kvRename(oldKey: string, newKeyRaw: string): void {
  if (props.readonly) return;
  const newKey = (newKeyRaw || '').trim();
  if (!newKey || newKey === oldKey) return;
  if (newKey in props.model) {
    ElMessage.warning(t('attendance.flows.kv.keyExists'));
    return;
  }
  const v = props.model[oldKey] ?? '';
  delete props.model[oldKey];
  props.model[newKey] = v;
  emit('change');
}
</script>

<template>
  <div>
    <div v-for="([k]) in Object.entries(model)" :key="k" class="kv-row">
      <el-input
        :model-value="k"
        :placeholder="keyPlaceholder"
        style="flex: 1"
        @change="(val: string) => kvRename(k, val)"
      />
      <el-input v-model="model[k]" :placeholder="valuePlaceholder" style="flex: 1" @input="emit('change')" />
      <el-button v-if="!readonly" size="small" @click="kvRemove(k)">
        <X class="w-3.5 h-3.5" aria-hidden="true" />
      </el-button>
    </div>
    <el-button v-if="!readonly" size="small" @click="kvAdd">+ {{ addLabel }}</el-button>
  </div>
</template>

<style scoped>
.kv-row {
  display: flex;
  gap: 8px;
  margin-bottom: 10px;
  align-items: center;
  flex-wrap: wrap;
}
</style>
