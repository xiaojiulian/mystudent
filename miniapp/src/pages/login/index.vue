<script setup lang="ts">
/**
 * 登录页（FR-1）：账号密码免图形验证码通道。
 * 失败文案一律原样展示服务端 message（FR-1.6），不做本地失败计数（D-8）。
 */
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { login } from '@/api/auth'
import { ATTENDANCE_PAGE, resetRedirectFlag } from '@/utils/navigate'
import { clearSession, isLoggedIn, saveSession } from '@/store/session'
import { errorMessage } from '@/utils/format'

const username = ref('')
const password = ref('')
const loading = ref(false)
const errorText = ref('')

/** FR-2.4：已登录状态下进入登录页直接跳考勤页。 */
onShow(() => {
  resetRedirectFlag()
  if (isLoggedIn()) {
    uni.switchTab({ url: ATTENDANCE_PAGE })
  }
})

async function onSubmit(): Promise<void> {
  // FR-1.4：请求期间不可重复提交（防连点误触发风控计数）
  if (loading.value) {
    return
  }
  errorText.value = ''

  // FR-1.2：提交前非空校验，不满足不发请求
  const name = username.value.trim()
  if (!name) {
    errorText.value = '请输入用户名'
    return
  }
  if (!password.value) {
    errorText.value = '请输入密码'
    return
  }

  loading.value = true
  try {
    const result = await login({ username: name, password: password.value })

    // FR-1.8：防御性角色校验（服务端已拒绝非学生，理论上不可达）
    if (!result.user || result.user.role !== 'STUDENT') {
      clearSession()
      errorText.value = '该登录通道仅面向学生账号，请使用 Web 端登录'
      return
    }

    saveSession(result)
    password.value = ''
    uni.switchTab({ url: ATTENDANCE_PAGE })
  } catch (err) {
    errorText.value = errorMessage(err, '登录失败，请稍后重试')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <view class="miniapp-page login-page">
    <view class="login-page__brand">
      <text class="login-page__title" aria-role="heading">学生登录</text>
      <text class="login-page__subtitle">仅限学生账号</text>
    </view>

    <view class="panel">
      <view class="field">
        <text class="field__label">用户名</text>
        <input
          v-model="username"
          class="field__input"
          type="text"
          :maxlength="50"
          placeholder="请输入用户名"
          placeholder-class="field__placeholder"
          aria-label="用户名"
        />
      </view>

      <view class="field">
        <text class="field__label">密码</text>
        <input
          v-model="password"
          class="field__input"
          password
          placeholder="请输入密码"
          placeholder-class="field__placeholder"
          aria-label="密码"
          @confirm="onSubmit"
        />
      </view>

      <!-- A11Y-5：错误以文本呈现，不仅靠边框变色 -->
      <text v-if="errorText" class="login-page__error" aria-role="alert">{{ errorText }}</text>

      <button
        class="btn btn--primary login-page__submit"
        :disabled="loading"
        :class="{ 'btn--disabled': loading }"
        @tap="onSubmit"
      >
        {{ loading ? '登录中…' : '登录' }}
      </button>
    </view>

    <text class="login-page__tip text-secondary">本通道免图形验证码，连续失败 5 次将锁定账号 10 分钟。</text>
  </view>
</template>

<style lang="scss" scoped>
.login-page {
  display: flex;
  flex-direction: column;
  justify-content: center;
  min-height: 100vh;
}

.login-page__brand {
  margin-bottom: 32rpx;
  padding: 0 8rpx;
}

.login-page__title {
  display: block;
  font-size: 48rpx;
  font-weight: 700;
  color: $color-text;
}

.login-page__subtitle {
  display: block;
  margin-top: 8rpx;
  font-size: 26rpx;
  color: $color-text-secondary;
}

.field {
  margin-bottom: 24rpx;
}

.field__label {
  display: block;
  font-size: 26rpx;
  color: $color-text-secondary;
  margin-bottom: 8rpx;
}

.field__input {
  width: 100%;
  min-height: 88rpx;
  padding: 0 20rpx;
  box-sizing: border-box;
  border: 1rpx solid $color-border;
  border-radius: 12rpx;
  font-size: 30rpx;
  color: $color-text;
  background-color: $color-surface;
}

.field__placeholder {
  /* A11Y-2：占位符属正文文本，须 ≥4.5:1（原 #8a919f 仅 3.2:1） */
  color: $color-text-secondary;
}

.login-page__error {
  display: block;
  margin-bottom: 16rpx;
  font-size: 26rpx;
  color: $color-absent;
  word-break: break-all;
}

.login-page__submit {
  width: 100%;
  margin-top: 8rpx;
}

.login-page__tip {
  display: block;
  margin-top: 24rpx;
  font-size: 24rpx;
  padding: 0 8rpx;
}
</style>
