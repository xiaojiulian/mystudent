<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { changePassword } from '@/api/auth'
import { getMyStudentProfile } from '@/api/student'
import { useUserStore } from '@/store/user'
import { roleLabel } from '@/config/roles'
import { DASH, errorMessage } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import type { Student } from '@/types'

/**
 * 个人中心（PG-24，design.md v2.0 §7.1.3）。
 * - 展示当前账号信息与绑定主体；学生额外展示本人学籍档案（学号 / 班级）；
 * - 修改密码：原密码 + 新密码（6–50）+ 确认一致；成功后清会话并跳登录（Q-14）；
 * - 任何位置不回显口令明文（BR-10 / D-7）。
 */
const router = useRouter()
const userStore = useUserStore()

const roleText = computed(() => roleLabel(userStore.role))

/* ------------------------------------------------------------------ 学生档案 */

const studentProfile = ref<Student | null>(null)
const profileLoading = ref(false)
const profileError = ref('')

async function loadStudentProfile(): Promise<void> {
  if (!userStore.isStudent) {
    return
  }
  profileLoading.value = true
  profileError.value = ''
  try {
    studentProfile.value = await getMyStudentProfile()
  } catch (err) {
    profileError.value = errorMessage(err, '档案加载失败，请重试')
    studentProfile.value = null
  } finally {
    profileLoading.value = false
  }
}

/* ------------------------------------------------------------------ 修改密码 */

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()

interface PasswordModel {
  oldPassword: string
  newPassword: string
  confirmPassword: string
}

function emptyForm(): PasswordModel {
  return { oldPassword: '', newPassword: '', confirmPassword: '' }
}

const form = reactive<PasswordModel>(emptyForm())
let snapshot = JSON.stringify(form)

const dirty = computed(() => JSON.stringify(form) !== snapshot)

const rules: FormRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 50, message: '密码长度为 6–50 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule: unknown, value: string, callback: (error?: string | Error) => void) => {
        if (!value) {
          callback()
          return
        }
        if (value !== form.newPassword) {
          callback(new Error('两次输入的新密码不一致'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

function openDialog(): void {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value || saving.value) {
    return
  }
  saving.value = true
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    saving.value = false
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  try {
    await changePassword({ oldPassword: form.oldPassword, newPassword: form.newPassword })
    dialogVisible.value = false
    ElMessage.success('密码已修改，请重新登录')
    // 修改密码后清会话并要求重新登录（Q-14 / FR-ACC-04）。
    try {
      await userStore.logout()
    } catch {
      // 退出接口失败不阻断；会话已在 store 内清除。
    }
    router.replace({ name: 'login' })
  } catch {
    // 原密码错误等原因由请求层提示，保留弹窗与已填内容。
  } finally {
    saving.value = false
  }
}

onMounted(loadStudentProfile)
</script>

<template>
  <div class="page-card">
    <PageHeader title="个人中心" description="查看账号信息与绑定主体，并在此修改登录密码。">
      <template #actions>
        <el-button type="primary" :icon="'Key'" @click="openDialog">修改密码</el-button>
      </template>
    </PageHeader>

    <section aria-label="账号信息">
      <h2 class="section-title">账号信息</h2>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="登录名">
          <span class="mono">{{ userStore.user?.username || DASH }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="姓名">{{ userStore.user?.realName || DASH }}</el-descriptions-item>
        <el-descriptions-item label="角色">{{ roleText }}</el-descriptions-item>
        <el-descriptions-item label="绑定主体 ID">
          <span class="mono">{{ userStore.refId ?? DASH }}</span>
        </el-descriptions-item>
      </el-descriptions>
    </section>

    <section v-if="userStore.isStudent" class="student-section" aria-label="学籍信息">
      <h2 class="section-title">学籍信息</h2>
      <AsyncBlock
        :error="profileError"
        :loading="profileLoading"
        min-height="120px"
        @retry="loadStudentProfile"
      >
        <el-descriptions v-if="studentProfile" :column="2" border>
          <el-descriptions-item label="学号">
            <span class="mono">{{ studentProfile.studentNo || DASH }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="班级">{{ studentProfile.clazzName || '未分班' }}</el-descriptions-item>
        </el-descriptions>
      </AsyncBlock>
    </section>

    <FormDialog
      v-model="dialogVisible"
      title="修改密码"
      :design-width="480"
      :dirty="dirty"
      :saving="saving"
      confirm-text="确认修改"
      @confirm="handleSubmit"
    >
      <el-form ref="formRef" v-form-a11y :model="form" :rules="rules" label-width="100px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input
            v-model="form.oldPassword"
            type="password"
            autocomplete="current-password"
            show-password
            placeholder="请输入当前密码"
          />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input
            v-model="form.newPassword"
            type="password"
            autocomplete="new-password"
            show-password
            maxlength="50"
            placeholder="6–50 位新密码"
          />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            autocomplete="new-password"
            show-password
            maxlength="50"
            placeholder="请再次输入新密码"
          />
        </el-form-item>
        <p class="form-hint">密码修改成功后将退出登录，请使用新密码重新登录。</p>
      </el-form>
    </FormDialog>
  </div>
</template>

<style scoped>
.section-title {
  margin: 0 0 12px;
  font-size: 15px;
  font-weight: 600;
}

.student-section {
  margin-top: 20px;
}

.form-hint {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--sms-muted);
}
</style>
