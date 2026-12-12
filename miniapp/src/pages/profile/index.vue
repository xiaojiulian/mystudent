<script setup lang="ts">
/**
 * 个人中心（极简）：账号展示 + 退出登录（FR-1.9 / AC-15）。
 * 不含任何账号管理能力（范围边界）。
 */
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import AppHeader from '@/components/AppHeader.vue'
import { logout, me } from '@/api/auth'
import { clearSession, getUser, updateUser } from '@/store/session'
import { LOGIN_PAGE, ensureLoggedIn } from '@/utils/navigate'

const loggingOut = ref(false)
const user = computed(() => getUser())

async function onLogout(): Promise<void> {
  if (loggingOut.value) {
    return
  }
  loggingOut.value = true
  try {
    // 退出接口失败不阻塞本地退出（FR-1.9）
    await logout()
  } catch {
    // 忽略：本地会话仍需清除
  } finally {
    clearSession()
    loggingOut.value = false
    uni.reLaunch({ url: LOGIN_PAGE })
  }
}

onShow(async () => {
  if (!ensureLoggedIn()) {
    return
  }
  try {
    // 可选刷新：失败静默回退本地缓存的 user
    updateUser(await me())
  } catch {
    // 静默回退
  }
})
</script>

<template>
  <view class="miniapp-page">
    <AppHeader title="个人中心" :show-profile="false" />

    <view class="panel">
      <text class="panel__title">账号信息</text>
      <view class="info-row">
        <text class="info-row__label">姓名</text>
        <text class="info-row__value">{{ user?.realName || '—' }}</text>
      </view>
      <view class="info-row">
        <text class="info-row__label">用户名</text>
        <text class="info-row__value">{{ user?.username || '—' }}</text>
      </view>
      <view class="info-row">
        <text class="info-row__label">角色</text>
        <text class="info-row__value">学生</text>
      </view>
    </view>

    <button class="btn btn--danger" :disabled="loggingOut" @tap="onLogout">
      {{ loggingOut ? '退出中…' : '退出登录' }}
    </button>
  </view>
</template>

<style lang="scss" scoped>
.info-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 88rpx;
  border-bottom: 1rpx solid $color-border;

  &:last-child {
    border-bottom: none;
  }
}

.info-row__label {
  font-size: 28rpx;
  color: $color-text-secondary;
}

.info-row__value {
  font-size: 28rpx;
  color: $color-text;
  word-break: break-all;
}
</style>
