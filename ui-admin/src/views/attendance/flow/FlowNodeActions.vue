<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ArrowDown, ArrowUp, Copy, Trash2 } from '@lucide/vue';

/** 节点卡片右上角操作：上移 / 下移 / 复制 / 删除（照搬原 FlowNodeActions，TS 化 + 平台令牌）。 */
withDefaults(
  defineProps<{
    canMove?: boolean;
    first?: boolean;
    last?: boolean;
    copyLabel?: string;
    deleteLabel?: string;
    deleteDisabled?: boolean;
  }>(),
  { canMove: false, first: false, last: false, copyLabel: '', deleteLabel: '', deleteDisabled: false },
);

const emit = defineEmits<{
  move: [dir: number];
  copy: [];
  remove: [];
}>();

const { t } = useI18n();
</script>

<template>
  <span class="node-actions">
    <button
      v-if="canMove"
      type="button"
      :aria-label="t('attendance.flows.moveUp')"
      :title="t('attendance.flows.moveUp')"
      :disabled="first"
      @click.stop="emit('move', -1)"
    >
      <ArrowUp aria-hidden="true" />
    </button>
    <button
      v-if="canMove"
      type="button"
      :aria-label="t('attendance.flows.moveDown')"
      :title="t('attendance.flows.moveDown')"
      :disabled="last"
      @click.stop="emit('move', 1)"
    >
      <ArrowDown aria-hidden="true" />
    </button>
    <button
      v-if="copyLabel"
      type="button"
      :aria-label="copyLabel"
      :title="copyLabel"
      @click.stop="emit('copy')"
    >
      <Copy aria-hidden="true" />
    </button>
    <button
      type="button"
      class="remove"
      :aria-label="deleteLabel || t('common.delete')"
      :title="deleteLabel || t('common.delete')"
      :disabled="deleteDisabled"
      @click.stop="emit('remove')"
    >
      <Trash2 aria-hidden="true" />
    </button>
  </span>
</template>

<style scoped>
.node-actions {
  display: inline-flex;
  flex: none;
  gap: 3px;
}
button {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 1px solid transparent;
  border-radius: 7px;
  background: transparent;
  color: var(--bf-text-secondary);
  cursor: pointer;
}
button svg {
  width: 14px;
  height: 14px;
}
button:disabled {
  opacity: 0.32;
  cursor: default;
}
button:hover:not(:disabled) {
  background: var(--bf-accent-soft);
  color: var(--bf-accent);
}
button.remove:hover:not(:disabled) {
  background: color-mix(in srgb, var(--el-color-danger) 10%, transparent);
  color: var(--el-color-danger);
}
button:focus-visible {
  outline: 2px solid var(--bf-accent);
  outline-offset: 1px;
}
</style>
