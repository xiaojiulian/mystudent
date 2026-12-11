<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  createAccount,
  pageAccounts,
  resetAccountPassword,
  setAccountStatus,
  updateAccount
} from '@/api/account'
import { studentOptions } from '@/api/student'
import { teacherOptions } from '@/api/teacher'
import { ALL_ROLES, ROLE, roleLabel, roleTagType } from '@/config/roles'
import { useListPage } from '@/composables/useListPage'
import { confirmAction } from '@/composables/useConfirm'
import { DASH, formatDateTime } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { Account, AccountForm, AccountQuery, OptionItem } from '@/types'

/**
 * 账号管理（PG-23，仅管理员，design.md v2.0 §7.1.4）。
 * - 列表：登录名 / 姓名 / 角色 / 绑定主体 / 状态 / 创建时间，支持关键字、角色、状态筛选；
 * - 新增/编辑：账号名、姓名、角色、状态、角色绑定的教师/学生档案；
 * - 停用/启用、重置密码均为危险操作，二次确认（确认按钮为具体动作，取消不报错）；
 * - 任何入口都不回显口令明文（BR-10 / D-7）。
 */
const STATUS_ENABLED = 1
const STATUS_DISABLED = 0

function emptyForm(): AccountForm {
  return {
    username: '',
    password: '',
    realName: '',
    role: '',
    status: STATUS_ENABLED,
    teacherId: undefined,
    studentId: undefined
  }
}

const { query, list, total, loading, error, load, search, reset, changePage, changeSize } =
  useListPage<Account, AccountQuery>({
    createQuery: () => ({ page: 1, size: 10, keyword: '', role: undefined, status: undefined }),
    fetcher: (q) =>
      pageAccounts({
        page: q.page,
        size: q.size,
        keyword: q.keyword || undefined,
        role: q.role || undefined,
        status: q.status
      })
  })

const hasFilter = computed(
  () => Boolean(query.keyword) || Boolean(query.role) || query.status !== undefined
)

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<AccountForm>(emptyForm())
let snapshot = JSON.stringify(form)

const dirty = computed(() => JSON.stringify(form) !== snapshot)

/* ------------------------------------------------------------------ 选项加载 */

const teacherOpts = ref<OptionItem[]>([])
const studentOpts = ref<OptionItem[]>([])
const studentSearching = ref(false)

async function loadTeacherOptions(): Promise<void> {
  try {
    teacherOpts.value = await teacherOptions()
  } catch {
    teacherOpts.value = []
  }
}

/** 学生远程搜索（数据量大，按关键字拉取）。 */
async function searchStudentOptions(keyword: string): Promise<void> {
  studentSearching.value = true
  try {
    studentOpts.value = await studentOptions(keyword || undefined)
  } catch {
    studentOpts.value = []
  } finally {
    studentSearching.value = false
  }
}

/* ------------------------------------------------------------------ 表单校验 */

function optionalPassword(
  _rule: unknown,
  value: string,
  callback: (error?: string | Error) => void
): void {
  if (!value) {
    callback()
    return
  }
  if (value.length < 6 || value.length > 50) {
    callback(new Error('密码长度为 6–50 位'))
    return
  }
  callback()
}

const rules = computed<FormRules>(() => {
  const result: FormRules = {
    username: [
      { required: true, message: '请输入登录名', trigger: 'blur' },
      { max: 50, message: '登录名长度不能超过 50', trigger: 'blur' }
    ],
    realName: [
      { required: true, message: '请输入姓名', trigger: 'blur' },
      { max: 50, message: '姓名长度不能超过 50', trigger: 'blur' }
    ],
    role: [{ required: true, message: '请选择角色', trigger: 'change' }],
    // 新增必填初始密码；编辑留空表示不修改（design §7.1.4）。
    password:
      editingId.value === null
        ? [
            { required: true, message: '请输入初始密码', trigger: 'blur' },
            { min: 6, max: 50, message: '密码长度为 6–50 位', trigger: 'blur' }
          ]
        : [{ validator: optionalPassword, trigger: 'blur' }]
  }
  if (form.role === ROLE.TEACHER) {
    result.teacherId = [{ required: true, message: '请选择绑定的教师档案', trigger: 'change' }]
  }
  if (form.role === ROLE.STUDENT) {
    result.studentId = [{ required: true, message: '请选择绑定的学生档案', trigger: 'change' }]
  }
  return result
})

function roleText(row: Account): string {
  return row.roleLabel || roleLabel(row.role)
}

function subjectText(row: Account): string {
  if (row.role === ROLE.TEACHER) {
    return row.teacherName || DASH
  }
  if (row.role === ROLE.STUDENT) {
    return row.studentName || DASH
  }
  return DASH
}

function handleRoleChange(): void {
  form.teacherId = undefined
  form.studentId = undefined
  formRef.value?.clearValidate(['teacherId', 'studentId'])
}

/* ------------------------------------------------------------------ 新增 / 编辑 */

function openCreate(): void {
  editingId.value = null
  Object.assign(form, emptyForm())
  studentOpts.value = []
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

function openEdit(row: Account): void {
  editingId.value = row.id
  Object.assign(form, {
    username: row.username,
    password: '',
    realName: row.realName,
    role: row.role,
    status: row.status,
    teacherId: row.teacherId,
    studentId: row.studentId
  })
  // 让学生下拉先展示当前绑定项，避免编辑时显示为空白。
  studentOpts.value =
    row.studentId && row.studentName ? [{ id: row.studentId, label: row.studentName }] : []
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
  const payload: AccountForm = {
    username: form.username.trim(),
    realName: form.realName.trim(),
    role: form.role,
    status: form.status,
    teacherId: form.role === ROLE.TEACHER ? form.teacherId : undefined,
    studentId: form.role === ROLE.STUDENT ? form.studentId : undefined
  }
  if (form.password) {
    payload.password = form.password
  }
  try {
    if (editingId.value !== null) {
      await updateAccount(editingId.value, payload)
      ElMessage.success('修改成功')
    } else {
      await createAccount(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await load()
  } catch {
    // 服务端原因已提示，保留弹窗与已填内容（FR-IX-05）。
  } finally {
    saving.value = false
  }
}

/* ------------------------------------------------------------------ 停用 / 启用 */

async function handleToggleStatus(row: Account): Promise<void> {
  const nextStatus = row.status === STATUS_ENABLED ? STATUS_DISABLED : STATUS_ENABLED
  const action = nextStatus === STATUS_ENABLED ? '启用' : '停用'
  const consequence =
    nextStatus === STATUS_DISABLED
      ? '停用后该账号将无法登录（历史数据保留）。'
      : '启用后该账号可正常登录。'
  const ok = await confirmAction(`确认${action}账号「${row.username}」？${consequence}`, {
    title: `${action}账号`,
    confirmText: action
  })
  if (!ok) {
    return
  }
  try {
    await setAccountStatus(row.id, nextStatus)
    ElMessage.success(`已${action}`)
    await load()
  } catch {
    // 失败原因由请求层提示。
  }
}

/* ------------------------------------------------------------------ 重置密码 */

const resetVisible = ref(false)
const resetSaving = ref(false)
const resetTarget = ref<Account | null>(null)
const resetFormRef = ref<FormInstance>()
const resetForm = reactive({ newPassword: '' })

const resetRules: FormRules = {
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 50, message: '密码长度为 6–50 位', trigger: 'blur' }
  ]
}

const resetDirty = computed(() => resetForm.newPassword.length > 0)

function openReset(row: Account): void {
  resetTarget.value = row
  resetForm.newPassword = ''
  resetFormRef.value?.clearValidate()
  resetVisible.value = true
}

async function handleResetSubmit(): Promise<void> {
  if (resetSaving.value) {
    return
  }
  const target = resetTarget.value
  if (!target) {
    return
  }
  resetSaving.value = true
  const valid = await resetFormRef.value?.validate().catch(() => false)
  if (!valid) {
    resetSaving.value = false
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  const ok = await confirmAction(
    `确认重置账号「${target.username}」的密码？重置后该账号需使用新密码登录。`,
    { title: '重置密码', confirmText: '重置密码' }
  )
  if (!ok) {
    resetSaving.value = false
    return
  }
  try {
    await resetAccountPassword(target.id, resetForm.newPassword)
    ElMessage.success('密码已重置，请通过安全渠道将新密码告知用户')
    resetVisible.value = false
    resetForm.newPassword = ''
  } catch {
    // 失败原因由请求层提示。
  } finally {
    resetSaving.value = false
  }
}

onMounted(async () => {
  await Promise.all([load(), loadTeacherOptions()])
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="账号管理" description="管理登录账号、角色与业务主体绑定，可停用账号与重置密码。">
      <template #actions>
        <el-button type="primary" :icon="'Plus'" @click="openCreate">新增账号</el-button>
        <el-button :icon="'Refresh'" :loading="loading" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <div class="page-toolbar" role="search">
      <el-input
        v-model="query.keyword"
        class="toolbar-field"
        placeholder="按登录名 / 姓名搜索"
        clearable
        aria-label="按登录名或姓名搜索"
        :prefix-icon="'Search'"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select
        v-model="query.role"
        class="toolbar-field-sm"
        placeholder="全部角色"
        clearable
        aria-label="按角色筛选"
      >
        <el-option v-for="item in ALL_ROLES" :key="item" :label="roleLabel(item)" :value="item" />
      </el-select>
      <el-select
        v-model="query.status"
        class="toolbar-field-sm"
        placeholder="全部状态"
        clearable
        aria-label="按状态筛选"
      >
        <el-option label="启用" :value="STATUS_ENABLED" />
        <el-option label="停用" :value="STATUS_DISABLED" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="search">查询</el-button>
      <el-button :icon="'Refresh'" @click="reset">重置</el-button>
    </div>

    <AsyncBlock :error="error" @retry="load">
      <section class="table-scroll" role="region" aria-label="账号列表">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column label="登录名" width="150">
            <template #default="{ row }">
              <span class="mono">{{ row.username }}</span>
            </template>
          </el-table-column>
          <el-table-column label="姓名" width="120">
            <template #default="{ row }">{{ row.realName || DASH }}</template>
          </el-table-column>
          <el-table-column label="角色" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="roleTagType(row.role)" size="small" effect="plain">{{ roleText(row) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="绑定主体" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">{{ subjectText(row) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="row.status === STATUS_ENABLED ? 'success' : 'info'" size="small" effect="plain">
                {{ row.status === STATUS_ENABLED ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="170">
            <template #default="{ row }">
              <span class="mono">{{ formatDateTime(row.createdAt) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right" align="center">
            <template #default="{ row }">
              <el-button link type="primary" :aria-label="`编辑账号 ${row.username}`" @click="openEdit(row)">
                编辑
              </el-button>
              <el-button
                link
                :type="row.status === STATUS_ENABLED ? 'danger' : 'success'"
                :aria-label="`${row.status === STATUS_ENABLED ? '停用' : '启用'}账号 ${row.username}`"
                @click="handleToggleStatus(row)"
              >
                {{ row.status === STATUS_ENABLED ? '停用' : '启用' }}
              </el-button>
              <el-button
                link
                type="warning"
                :aria-label="`重置账号 ${row.username} 的密码`"
                @click="openReset(row)"
              >
                重置密码
              </el-button>
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="loading"
              :filtered="hasFilter"
              empty-text="暂无账号数据"
              filtered-text="没有符合条件的账号"
              create-text="新增账号"
              @clear="reset"
              @create="openCreate"
            />
          </template>
        </el-table>
      </section>
    </AsyncBlock>

    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        background
        aria-label="账号列表分页"
        @current-change="changePage"
        @size-change="changeSize"
      />
    </div>

    <FormDialog
      v-model="dialogVisible"
      :title="editingId ? '编辑账号' : '新增账号'"
      :design-width="600"
      :dirty="dirty"
      :saving="saving"
      @confirm="handleSubmit"
    >
      <el-form ref="formRef" v-form-a11y :model="form" :rules="rules" label-width="90px">
        <el-form-item label="登录名" prop="username">
          <el-input v-model="form.username" maxlength="50" placeholder="如 stu2024001" />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="form.realName" maxlength="50" placeholder="请输入真实姓名" />
        </el-form-item>
        <el-form-item label="角色" prop="role">
          <el-select v-model="form.role" placeholder="请选择角色" style="width: 100%" @change="handleRoleChange">
            <el-option v-for="item in ALL_ROLES" :key="item" :label="roleLabel(item)" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.role === ROLE.TEACHER" label="教师档案" prop="teacherId">
          <el-select v-model="form.teacherId" placeholder="请选择绑定的教师" filterable style="width: 100%">
            <el-option v-for="item in teacherOpts" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.role === ROLE.STUDENT" label="学生档案" prop="studentId">
          <el-select
            v-model="form.studentId"
            placeholder="输入学号 / 姓名搜索"
            filterable
            remote
            :remote-method="searchStudentOptions"
            :loading="studentSearching"
            style="width: 100%"
          >
            <el-option v-for="item in studentOpts" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="启用" :value="STATUS_ENABLED" />
            <el-option label="停用" :value="STATUS_DISABLED" />
          </el-select>
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            autocomplete="new-password"
            show-password
            maxlength="50"
            :placeholder="editingId ? '留空表示不修改密码' : '6–50 位初始密码'"
          />
        </el-form-item>
      </el-form>
    </FormDialog>

    <FormDialog
      v-model="resetVisible"
      title="重置密码"
      :design-width="480"
      :dirty="resetDirty"
      :saving="resetSaving"
      confirm-text="重置密码"
      @confirm="handleResetSubmit"
    >
      <el-form ref="resetFormRef" v-form-a11y :model="resetForm" :rules="resetRules" label-width="90px">
        <el-form-item label="新密码" prop="newPassword">
          <el-input
            v-model="resetForm.newPassword"
            type="password"
            autocomplete="new-password"
            show-password
            maxlength="50"
            placeholder="6–50 位新密码"
          />
        </el-form-item>
        <p class="form-hint">重置后不会在页面回显密码，请通过安全渠道告知用户。</p>
      </el-form>
    </FormDialog>
  </div>
</template>

<style scoped>
.form-hint {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--sms-muted);
}
</style>
