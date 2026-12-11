<script setup lang="ts">
/**
 * 页面标题区（FR-IX-01 / FR-A11Y-02）：每页唯一 h1 + 可选说明 + 右侧操作。
 * h1 带 data-page-heading，供路由切换后聚焦（FR-NAV-05）。
 */
defineProps<{
  title: string
  description?: string
}>()
</script>

<template>
  <div class="page-header">
    <div class="page-header-row">
      <div>
        <h1 class="page-title" data-page-heading tabindex="-1">{{ title }}</h1>
        <p v-if="description" class="page-subtitle">{{ description }}</p>
      </div>
      <div v-if="$slots.actions" class="page-header-actions">
        <slot name="actions" />
      </div>
    </div>
  </div>
</template>

<style scoped>
.page-header-row {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: flex-start;
  justify-content: space-between;
}

.page-header-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.page-title:focus {
  outline: none;
}

.page-title:focus-visible {
  outline: 2px solid var(--sms-focus);
  outline-offset: 2px;
}
</style>
