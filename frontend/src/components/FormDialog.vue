<script setup lang="ts">
import { computed, ref, watch } from 'vue'

/**
 * 统一表单弹窗（FR-RSP-05 / FR-IX-07 / FR-IX-09 / FR-A11Y-05）。
 *
 * 说明：Element Plus 的 el-dialog 自带 role="dialog"、aria-modal="true"、Esc 关闭、
 * 打开时焦点进入、关闭后焦点返回触发元素。本组件在其之上补齐：
 * - 宽度统一 min(90vw, 设计宽度)，高度 ≤90vh、内容区滚动、底部按钮常驻；
 * - 「有未保存修改」关闭需二次确认（X / 遮罩 / Esc / 底部「取消」四条路径一致）；
 * - 对话框可访问名称：使用 el-dialog 通过 #header 插槽回传的 titleId，
 *   使根节点 role="dialog" 的 aria-labelledby 能正确解析到本标题
 *   （element-plus 2.14.9：指定 #header 插槽且未传 title 时，内部 aria-labelledby
 *   指向其自身 useId()；必须复用该 id，否则为悬挂引用、读屏无名称，FR-A11Y-05/AC-7）。
 */
const props = defineProps<{
  modelValue: boolean
  title: string
  /** 设计宽度（px）；实际宽度取 min(90vw, designWidth)。 */
  designWidth?: number
  /** 表单是否有未保存修改。 */
  dirty?: boolean
  /** 保存中：禁止关闭。 */
  saving?: boolean
  confirmText?: string
  cancelText?: string
  confirmLoading?: boolean
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'confirm'): void
  (e: 'closed'): void
}>()

const visible = ref(props.modelValue)

watch(
  () => props.modelValue,
  (value) => {
    visible.value = value
  }
)

const dialogWidth = computed(() => `min(90vw, ${props.designWidth ?? 600}px)`)

/** 有未保存修改时二次确认；无修改直接放行（FR-IX-07）。 */
async function confirmDiscard(): Promise<boolean> {
  if (!props.dirty) {
    return true
  }
  const { confirmAction } = await import('@/composables/useConfirm')
  return confirmAction('表单有未保存的修改，确定要放弃并关闭吗？', {
    title: '放弃修改',
    confirmText: '放弃修改',
    type: 'warning'
  })
}

/**
 * 底部「取消」：与 X / 遮罩 / Esc 走同一确认路径，避免「取消」绕过脏表单保护
 * （element-plus 的 before-close 只在用户交互关闭时触发，不覆盖编程式关闭，故需在此显式处理）。
 */
async function close(): Promise<void> {
  if (props.saving) {
    return
  }
  if (!(await confirmDiscard())) {
    return
  }
  emit('update:modelValue', false)
}

/** X / 遮罩 / Esc 关闭：与「取消」一致的脏表单二次确认（FR-IX-07）。 */
async function handleBeforeClose(done: () => void): Promise<void> {
  if (props.saving) {
    return
  }
  if (!(await confirmDiscard())) {
    return
  }
  done()
}

function handleClosed(): void {
  emit('update:modelValue', false)
  emit('closed')
}
</script>

<template>
  <el-dialog
    v-model="visible"
    :width="dialogWidth"
    :close-on-click-modal="!saving"
    :close-on-press-escape="!saving"
    :show-close="!saving"
    :before-close="handleBeforeClose"
    class="form-dialog"
    align-center
    destroy-on-close
    append-to-body
    @closed="handleClosed"
  >
    <template #header="{ titleId }">
      <h2 :id="titleId" class="form-dialog-title">{{ title }}</h2>
    </template>
    <div class="form-dialog-body">
      <slot />
    </div>
    <template #footer>
      <div class="form-dialog-footer">
        <el-button :disabled="saving" @click="close">{{ cancelText ?? '取消' }}</el-button>
        <el-button type="primary" :loading="confirmLoading ?? saving" @click="emit('confirm')">
          {{ confirmText ?? '保存' }}
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped>
.form-dialog-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
}

.form-dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

:deep(.form-dialog) {
  max-height: 90vh;
  display: flex;
  flex-direction: column;
}

:deep(.form-dialog .el-dialog__body) {
  max-height: calc(90vh - 160px);
  overflow-y: auto;
}
</style>
