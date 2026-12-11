<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { getCaptcha } from '@/api/auth'
import { useUserStore } from '@/store/user'
import { safeRedirect } from '@/router'
import { errorMessage } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const formRef = ref<FormInstance>()
const submitting = ref(false)
const captchaLoading = ref(false)
const captchaImage = ref('')

// 不预填、不展示任何账号或口令（D-7 / FR-LOGIN-02 / BR-10）。
const form = reactive({
  username: '',
  password: '',
  captchaId: '',
  captchaCode: ''
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

async function refreshCaptcha(): Promise<void> {
  captchaLoading.value = true
  try {
    const captcha = await getCaptcha()
    captchaImage.value = captcha.image
    form.captchaId = captcha.captchaId
    form.captchaCode = ''
  } catch (err) {
    ElMessage.error(errorMessage(err, '验证码加载失败，请点击重试'))
  } finally {
    captchaLoading.value = false
  }
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value || submitting.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    focusFirstInvalidField()
    return
  }
  submitting.value = true
  try {
    await userStore.login({ ...form })
    ElMessage.success('登录成功')
    // 仅接受站内路径，避免开放重定向（FR-LOGIN-05）。
    const redirect = safeRedirect(route.query.redirect)
    router.replace(redirect)
  } catch {
    // 失败原因由请求层统一提示（服务端 message）；失败后刷新验证码并清空输入（FR-LOGIN-04）。
    await refreshCaptcha()
  } finally {
    submitting.value = false
  }
}

onMounted(refreshCaptcha)
</script>

<template>
  <div class="login-page">
    <div class="login-panel">
      <div class="login-intro">
        <h1>学生管理系统</h1>
        <p>Student Management System</p>
        <ul>
          <li>学生、教师、班级、课程与成绩一体化管理</li>
          <li>统一登录、按角色授予功能与数据范围</li>
          <li>数据看板实时呈现学情分布</li>
        </ul>
      </div>

      <div class="login-form">
        <h2>账号登录</h2>
        <el-form
          ref="formRef"
          v-form-a11y
          :model="form"
          :rules="rules"
          label-position="top"
          @keyup.enter="handleSubmit"
        >
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model="form.username"
              autocomplete="username"
              placeholder="请输入用户名"
              size="large"
              :prefix-icon="'User'"
            />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              autocomplete="current-password"
              placeholder="请输入密码"
              size="large"
              show-password
              :prefix-icon="'Lock'"
            />
          </el-form-item>
          <el-form-item label="验证码" prop="captchaCode">
            <div class="captcha-row">
              <el-input
                v-model="form.captchaCode"
                placeholder="请输入验证码"
                size="large"
                maxlength="4"
                aria-label="验证码"
              />
              <button
                type="button"
                class="captcha-btn"
                aria-label="刷新验证码图片"
                :disabled="captchaLoading"
                @click="refreshCaptcha"
              >
                <img v-if="captchaImage" :src="captchaImage" alt="验证码图片，点击可刷新" class="captcha-img" />
                <span v-else class="captcha-placeholder">加载中</span>
              </button>
            </div>
            <button type="button" class="captcha-refresh" @click="refreshCaptcha">看不清？换一张</button>
          </el-form-item>
          <el-button
            type="primary"
            size="large"
            class="submit-btn"
            :loading="submitting"
            @click="handleSubmit"
          >
            登录
          </el-button>
        </el-form>
      </div>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 16px;
  background: linear-gradient(135deg, #1f2d3d 0%, #2f6fed 100%);
}

.login-panel {
  display: flex;
  width: 880px;
  max-width: 100%;
  min-height: 460px;
  background: #fff;
  border-radius: 16px;
  overflow: hidden;
  box-shadow: 0 20px 60px rgba(15, 23, 42, 0.3);
}

.login-intro {
  flex: 1;
  padding: 48px 40px;
  color: #fff;
  background: linear-gradient(150deg, #2f6fed 0%, #1b4bb8 100%);
}

.login-intro h1 {
  font-size: 28px;
  margin: 0 0 6px;
}

.login-intro p {
  opacity: 0.85;
  margin: 0 0 28px;
  font-size: 13px;
  letter-spacing: 1px;
}

.login-intro ul {
  padding-left: 18px;
  line-height: 2;
  font-size: 13px;
  opacity: 0.95;
}

.login-form {
  width: 360px;
  max-width: 100%;
  padding: 48px 40px;
}

.login-form h2 {
  margin: 0 0 20px;
  font-size: 20px;
}

.captcha-row {
  display: flex;
  gap: 10px;
  width: 100%;
}

/* 验证码刷新：原生按钮，键盘可达、有可访问名称（FR-A11Y-12）。 */
.captcha-btn {
  height: 40px;
  width: 120px;
  padding: 0;
  border: 1px solid var(--sms-border);
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  flex-shrink: 0;
  overflow: hidden;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.captcha-btn:disabled {
  cursor: progress;
}

.captcha-img {
  height: 38px;
  width: 118px;
  display: block;
}

.captcha-placeholder {
  font-size: 12px;
  color: var(--sms-muted);
}

.captcha-refresh {
  margin-top: 6px;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--sms-primary-strong);
  font-size: 13px;
  cursor: pointer;
  text-decoration: underline;
}

.submit-btn {
  width: 100%;
  margin-top: 8px;
}

@media (max-width: 720px) {
  .login-intro {
    display: none;
  }

  .login-form {
    width: 100%;
    padding: 32px 24px;
  }

  .login-panel {
    min-height: 0;
  }
}

@media (max-width: 360px) {
  .login-form {
    padding: 24px 16px;
  }

  .captcha-btn {
    width: 104px;
  }

  .captcha-img {
    width: 102px;
  }
}
</style>
