<script setup lang="ts">
/** 页面头部：标题 + 右侧「我的」入口（profile 页自身隐藏入口）。 */
withDefaults(
  defineProps<{
    title: string
    showProfile?: boolean
  }>(),
  { showProfile: true }
)

function goProfile(): void {
  uni.navigateTo({ url: '/pages/profile/index' })
}
</script>

<template>
  <view class="app-header">
    <text class="app-header__title" aria-role="heading">{{ title }}</text>
    <view
      v-if="showProfile"
      class="app-header__action tap-target"
      aria-role="button"
      aria-label="打开个人中心"
      @tap="goProfile"
    >
      <text class="app-header__action-text">我的</text>
    </view>
  </view>
</template>

<style lang="scss" scoped>
.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 24rpx;
}

.app-header__title {
  font-size: 38rpx;
  font-weight: 700;
  color: $color-text;
}

.app-header__action {
  padding: 0 20rpx;
}

.app-header__action-text {
  font-size: 28rpx;
  color: $color-primary;
}
</style>
