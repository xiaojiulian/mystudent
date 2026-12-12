<script setup lang="ts">
/** 汇总数值卡片：aria-label 保证读屏可理解「出勤率 86.4%」这类数值（A11Y-4）。 */
withDefaults(
  defineProps<{
    label: string
    value: string
    hint?: string
    ariaLabel?: string
  }>(),
  { hint: '', ariaLabel: '' }
)
</script>

<template>
  <view class="stat-card" :aria-label="ariaLabel || `${label} ${value}`">
    <text class="stat-card__label">{{ label }}</text>
    <text class="stat-card__value">{{ value }}</text>
    <text v-if="hint" class="stat-card__hint">{{ hint }}</text>
  </view>
</template>

<style lang="scss" scoped>
.stat-card {
  flex: 0 0 calc(50% - 12rpx);
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  background-color: $color-surface;
  border: 1rpx solid $color-border;
  border-radius: 16rpx;
  padding: 24rpx;
  margin-bottom: 24rpx;
  box-sizing: border-box;
}

.stat-card__label {
  font-size: 26rpx;
  color: $color-text-secondary;
}

.stat-card__value {
  font-size: 44rpx;
  font-weight: 600;
  color: $color-text;
  margin-top: 8rpx;
  word-break: break-all;
}

.stat-card__hint {
  font-size: 22rpx;
  color: $color-text-secondary;
  margin-top: 8rpx;
}
</style>
