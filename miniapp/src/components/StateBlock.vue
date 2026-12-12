<script setup lang="ts">
/** 状态块：加载 / 空 / 错误 / 无权四态，每种都有文字说明（A11Y-7，FR-6.1/6.2）。 */
withDefaults(
  defineProps<{
    state: 'loading' | 'empty' | 'error' | 'forbidden'
    message?: string
    /** 是否显示重试按钮（仅错误态显示，空态绝不带重试）。 */
    retryable?: boolean
    retryText?: string
  }>(),
  {
    message: '',
    retryable: false,
    retryText: '重试'
  }
)

const emit = defineEmits<{ (e: 'retry'): void }>()

function onRetry(): void {
  emit('retry')
}
</script>

<template>
  <view class="state-block" aria-role="status" :aria-label="message || state">
    <text v-if="state === 'loading'" class="state-block__text">正在加载…</text>
    <text v-else-if="state === 'empty'" class="state-block__text">{{ message || '暂无数据' }}</text>
    <template v-else-if="state === 'forbidden'">
      <text class="state-block__title">无权访问</text>
      <text class="state-block__text">{{ message || '当前账号无权访问该数据' }}</text>
    </template>
    <template v-else>
      <text class="state-block__title">加载失败</text>
      <text class="state-block__text">{{ message || '请求失败，请稍后重试' }}</text>
      <button v-if="retryable" class="btn btn--ghost state-block__retry" @tap="onRetry">
        {{ retryText }}
      </button>
    </template>
  </view>
</template>

<style lang="scss" scoped>
.state-block {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 64rpx 32rpx;
  text-align: center;
}

.state-block__title {
  font-size: 30rpx;
  font-weight: 600;
  color: $color-text;
  margin-bottom: 12rpx;
}

.state-block__text {
  font-size: 28rpx;
  color: $color-text-secondary;
  word-break: break-all;
}

.state-block__retry {
  margin-top: 24rpx;
  min-width: 240rpx;
}
</style>
