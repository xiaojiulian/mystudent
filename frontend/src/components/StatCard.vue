<script setup lang="ts">
/**
 * 指标卡（FR-DASH-01/04/06 / D-5）：
 * - 值 + 口径说明（副标题/tooltip）；
 * - 空数据（null）显示「—」，不以 0 冒充。
 */
defineProps<{
  label: string
  /** 已格式化文本；null/undefined 显示「—」。 */
  value: string | null | undefined
  hint?: string
  icon?: string
  color?: string
}>()

const DASH = '—'
</script>

<template>
  <div class="page-card stat-card">
    <div v-if="icon" class="stat-icon" :style="{ background: (color ?? '#2f6fed') + '1a', color: color ?? '#2f6fed' }">
      <el-icon :size="18" aria-hidden="true"><component :is="icon" /></el-icon>
    </div>
    <div class="stat-body">
      <div class="stat-label">
        {{ label }}
        <el-tooltip v-if="hint" :content="hint" placement="top">
          <el-icon class="stat-hint" aria-hidden="true"><QuestionFilled /></el-icon>
        </el-tooltip>
        <span v-if="hint" class="visually-hidden">（口径：{{ hint }}）</span>
      </div>
      <div class="stat-value" :style="{ color: color ?? '#1f2937' }">{{ value ?? DASH }}</div>
      <div v-if="hint" class="stat-hint-text">{{ hint }}</div>
    </div>
  </div>
</template>

<style scoped>
.stat-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  height: 100%;
}

.stat-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-body {
  min-width: 0;
}

.stat-label {
  color: var(--sms-muted);
  font-size: 12px;
  margin-bottom: 2px;
  display: flex;
  align-items: center;
  gap: 4px;
}

.stat-hint {
  cursor: help;
}

.stat-value {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.2;
}

.stat-hint-text {
  color: var(--sms-muted);
  font-size: 11px;
  margin-top: 2px;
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
