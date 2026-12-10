<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { getCaptcha } from '@/api/auth'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const formRef = ref<FormInstance>()
const submitting = ref(false)
const captchaImage = ref('')

const form = reactive({
  username: 'admin',
  password: '123456',
  captchaId: '',
  captchaCode: ''
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

async function refreshCaptcha(): Promise<void> {
  try {
    const captcha = await getCaptcha()
    captchaImage.value = captcha.image
    form.captchaId = captcha.captchaId
    form.captchaCode = ''
  } catch {
    ElMessage.error('验证码加载失败，请稍后重试')
  }
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  submitting.value = true
  try {
    await userStore.login({ ...form })
    ElMessage.success('登录成功')
    const redirect = (route.query.redirect as string) || '/dashboard'
    router.push(redirect)
  } catch {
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
          <li>JWT 无状态登录，BCrypt 密码加密</li>
          <li>数据看板实时呈现学情分布</li>
        </ul>
      </div>

      <div class="login-form">
        <h2>账号登录</h2>
        <p class="text-muted">演示账号：admin / 123456</p>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @keyup.enter="handleSubmit">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="请输入用户名" size="large" :prefix-icon="'User'" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              size="large"
              show-password
              :prefix-icon="'Lock'"
            />
          </el-form-item>
          <el-form-item label="验证码" prop="captchaCode">
            <div class="captcha-row">
              <el-input v-model="form.captchaCode" placeholder="请输入验证码" size="large" maxlength="4" />
              <img
                v-if="captchaImage"
                :src="captchaImage"
                alt="验证码"
                class="captcha-img"
                title="点击刷新"
                @click="refreshCaptcha"
              />
            </div>
          </el-form-item>
          <el-button type="primary" size="large" class="submit-btn" :loading="submitting" @click="handleSubmit">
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
  height: 100vh;
  background: linear-gradient(135deg, #1f2d3d 0%, #2f6fed 100%);
}

.login-panel {
  display: flex;
  width: 880px;
  max-width: calc(100vw - 32px);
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
  opacity: 0.75;
  margin: 0 0 28px;
  font-size: 13px;
  letter-spacing: 1px;
}

.login-intro ul {
  padding-left: 18px;
  line-height: 2;
  font-size: 13px;
  opacity: 0.92;
}

.login-form {
  width: 360px;
  padding: 48px 40px;
}

.login-form h2 {
  margin: 0 0 6px;
  font-size: 20px;
}

.login-form .text-muted {
  margin: 0 0 24px;
  font-size: 12px;
}

.captcha-row {
  display: flex;
  gap: 10px;
  width: 100%;
}

.captcha-img {
  height: 40px;
  width: 120px;
  border-radius: 6px;
  cursor: pointer;
  border: 1px solid #dcdfe6;
  flex-shrink: 0;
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
  }
}
</style>
