<script setup lang="ts">
/** 筛选容器：rpx 布局、可换行（窄屏不溢出，RWD-3）。 */
defineProps<{ title?: string }>()
</script>

<template>
  <view class="filter-bar panel">
    <text v-if="title" class="filter-bar__title">{{ title }}</text>
    <view class="filter-bar__content">
      <slot />
    </view>
  </view>
</template>

<style lang="scss" scoped>
.filter-bar__title {
  font-size: 28rpx;
  font-weight: 600;
  color: $color-text;
  margin-bottom: 16rpx;
  display: block;
}

.filter-bar__content {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
}
</style>
