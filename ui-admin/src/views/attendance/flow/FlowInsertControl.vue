<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { Plus } from '@lucide/vue';
import { kindMeta, type InsertGroup, type InsertItem } from './flowMeta';

/** 节点间“+”插入控件：分组菜单添加节点（照搬原 FlowInsertControl，TS 化 + 平台令牌）。 */
withDefaults(
  defineProps<{
    groups: InsertGroup[];
    open?: boolean;
    readonly?: boolean;
  }>(),
  { open: false, readonly: false },
);

const emit = defineEmits<{
  toggle: [];
  insert: [item: InsertItem];
}>();

const { t } = useI18n();
</script>

<template>
  <div class="plus-row" :class="{ readonly }">
    <button
      v-if="!readonly"
      type="button"
      class="plus-btn"
      :aria-label="t('attendance.flows.insertTitle')"
      :title="t('attendance.flows.insertTitle')"
      :aria-expanded="open"
      @click="emit('toggle')"
    >
      <Plus aria-hidden="true" />
    </button>
    <div v-if="open && !readonly" class="plus-menu">
      <strong>{{ t('attendance.flows.insertTitle') }}</strong>
      <div v-for="group in groups" :key="group.labelKey">
        <div class="group-label">{{ t(group.labelKey) }}</div>
        <div class="group-items">
          <button
            v-for="item in group.items"
            :key="item.kind + item.labelKey"
            type="button"
            :style="{ '--item-color': kindMeta(item.kind).color }"
            @click="emit('insert', item)"
          >
            <component :is="kindMeta(item.kind).icon" aria-hidden="true" />{{ t(item.labelKey) }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.plus-row {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  max-width: 100%;
  padding: 10px 0;
  min-height: 52px;
  position: relative;
}
.plus-row.readonly {
  min-height: 26px;
}
.plus-row::before {
  content: '';
  position: absolute;
  inset-block: 0;
  left: calc(50% - 1px);
  width: 2px;
  background: var(--bf-border-subtle);
}
.plus-btn {
  position: relative;
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  padding: 0;
  border-radius: 50%;
  border: 1px solid var(--bf-border-subtle);
  background: var(--bf-bg-surface);
  color: var(--bf-accent);
  cursor: pointer;
}
.plus-btn svg {
  width: 16px;
  height: 16px;
}
.plus-btn:hover,
.plus-btn[aria-expanded='true'] {
  background: var(--bf-accent);
  color: var(--el-color-white);
}
.plus-menu {
  position: relative;
  display: grid;
  gap: 9px;
  width: min(100%, 420px);
  margin-top: 8px;
  padding: 12px;
  border: 1px solid var(--bf-border-subtle);
  border-radius: 12px;
  background: var(--bf-bg-surface);
  color: var(--bf-text-primary);
  box-shadow: 0 6px 18px color-mix(in srgb, var(--bf-text-primary) 10%, transparent);
  font-size: 13px;
  z-index: 2;
}
.group-label {
  margin-bottom: 4px;
  color: var(--bf-text-secondary);
  font-size: 12px;
}
.group-items {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}
.group-items button {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 1px solid var(--bf-border-subtle);
  border-radius: 7px;
  padding: 5px 7px;
  background: var(--bf-bg-surface);
  color: var(--bf-text-primary);
  font: inherit;
  text-align: left;
  cursor: pointer;
}
.group-items button:hover {
  border-color: var(--item-color);
}
.group-items svg {
  width: 15px;
  height: 15px;
  color: var(--item-color);
  flex: none;
}
button:focus-visible {
  outline: 2px solid var(--bf-accent);
  outline-offset: 2px;
}
</style>
