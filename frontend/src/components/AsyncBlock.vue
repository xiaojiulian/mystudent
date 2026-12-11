<script setup lang="ts">
import { computed } from 'vue'

/**
 * 异步区块三态容器（FR-FBK-01 / FR-DASH-03）：加载 / 错误（含重试）/ 内容。
 * 单个区块失败只影响本区块，不会让整页空白。
 */
const props = defineProps<{
  loading?: boolean
  error?: string
  /** 加载态最小高度，避免布局跳动（FR-IX-12）。 */
  minHeight?: string
}>()

const emit = defineEmits<{
  (e: 'retry'): void
}>()

const hasError = computed(() => Boolean(props.error))
</script>

<template>
  <div class="async-block" :style="{ minHeight: minHeight ?? undefined }">
    <div v-if="loading" class="async-block-state" role="status" aria-live="polite">
      <el-skeleton :rows="4" animated />
      <span class="visually-hidden">正在加载</span>
    </div>
    <div v-else-if="hasError" class="async-block-state" role="alert">
      <el-result icon="error" :title="error" sub-title="请检查网络后重试">
        <template #extra>
          <el-button type="primary" @click="emit('retry')">重试</el-button>
        </template>
      </el-result>
    </div>
    <slot v-else />
  </div>
</template>

<style scoped>
.async-block {
  width: 100%;
}

.async-block-state {
  padding: 12px 0;
}

.visually-hidden {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}
</style>
