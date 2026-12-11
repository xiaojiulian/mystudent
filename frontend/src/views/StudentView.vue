<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  createStudent,
  deleteStudent,
  downloadStudentTemplate,
  exportStudents,
  importStudents,
  pageStudents,
  updateStudent
} from '@/api/student'
import { classOptions } from '@/api/clazz'
import { useUserStore } from '@/store/user'
import { useListPage } from '@/composables/useListPage'
import { confirmAction } from '@/composables/useConfirm'
import { STUDENT_STATUS, GENDER, dictItem } from '@/utils/constants'
import { errorMessage } from '@/utils/format'
import { saveBlob, timestampedName } from '@/utils/download'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import ImportDialog from '@/components/ImportDialog.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import type { OptionItem, Student, StudentForm, StudentQuery } from '@/types'

const router = useRouter()
const userStore = useUserStore()

const clazzOptions = ref<OptionItem[]>([])

const emptyForm = (): StudentForm => ({
  studentNo: '',
  name: '',
  gender: 1,
  birthday: undefined,
  clazzId: undefined,
  phone: '',
  email: '',
  enrollmentDate: undefined,
  status: 1,
  address: ''
})

const { query, list, total, loading, error, load, search, reset, changePage, changeSize, afterRemove } =
  useListPage<Student, StudentQuery>({
    createQuery: () => ({
      page: 1,
      size: 10,
      keyword: '',
      clazzId: undefined,
      status: undefined
    }),
    fetcher: (q) =>
      pageStudents({
        page: q.page,
        size: q.size,
        keyword: q.keyword || undefined,
        clazzId: q.clazzId,
        status: q.status
      })
  })

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<StudentForm>(emptyForm())
let snapshot = JSON.stringify(form)
/** 服务端返回的学号错误（如「学号已存在」），渲染到学号字段下方（FR-STU-03）。 */
const studentNoServerError = ref('')

const dirty = computed(() => JSON.stringify(form) !== snapshot)

const rules: FormRules = {
  studentNo: [
    { required: true, message: '请输入学号', trigger: 'blur' },
    { min: 4, max: 30, message: '学号长度为 4–30 位', trigger: 'blur' }
  ],
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  gender: [{ required: true, message: '请选择性别', trigger: 'change' }],
  phone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

const hasFilter = computed(
  () => Boolean(query.keyword) || query.clazzId !== undefined || query.status !== undefined
)

function statusMeta(status: number) {
  return dictItem(STUDENT_STATUS, status) ?? STUDENT_STATUS[0]
}

/** 导入 / 导出（PG-03 工具栏；导入仅对 A/T 开放）。 */
const importVisible = ref(false)
const exporting = ref(false)

function openDetail(row: Student): void {
  router.push({ name: 'student-detail', params: { id: row.id } })
}

function loadStudentTemplate(): Promise<Blob> {
  return downloadStudentTemplate()
}

function handleImported(): void {
  void load()
}

async function handleExport(): Promise<void> {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const blob = await exportStudents({
      keyword: query.keyword || undefined,
      clazzId: query.clazzId,
      status: query.status
    })
    saveBlob(blob, timestampedName('学生名单'))
    ElMessage.success('已导出当前筛选结果')
  } catch (err) {
    ElMessage.error(errorMessage(err, '导出失败，请重试'))
  } finally {
    exporting.value = false
  }
}

async function loadOptions(): Promise<void> {
  try {
    clazzOptions.value = await classOptions()
  } catch {
    // 选项加载失败不阻断列表；下拉为空。
  }
}

function openCreate(): void {
  editingId.value = null
  Object.assign(form, emptyForm())
  studentNoServerError.value = ''
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

function openEdit(row: Student): void {
  editingId.value = row.id
  Object.assign(form, {
    studentNo: row.studentNo,
    name: row.name,
    gender: row.gender,
    birthday: row.birthday,
    clazzId: row.clazzId,
    phone: row.phone ?? '',
    email: row.email ?? '',
    enrollmentDate: row.enrollmentDate,
    status: row.status,
    address: row.address ?? ''
  })
  studentNoServerError.value = ''
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value || saving.value) {
    return
  }
  // 同步加锁：双击 / 回车连发时第二次进入即被拦截，避免重复提交（FR-IX-05 / AC-3）。
  saving.value = true
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    saving.value = false
    // 校验失败：把焦点移到首个错误字段（FR-IX-06 / FR-A11Y-04）。
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  studentNoServerError.value = ''
  try {
    if (editingId.value) {
      await updateStudent(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createStudent({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await load()
  } catch (err) {
    // 服务端错误原因已由请求层统一提示（避免重复 toast，FR-FBK-03）；此处保留弹窗与已填内容（FR-IX-05）。
    const message = errorMessage(err)
    if (message.includes('学号')) {
      // 学号重复（BR-1）时把错误显示在学号字段下方并聚焦该字段，不关闭弹窗、不清空其他输入（FR-STU-03）。
      studentNoServerError.value = message
      await nextTick()
      formRef.value?.scrollToField('studentNo')
    }
  } finally {
    saving.value = false
  }
}

async function handleDisable(row: Student): Promise<void> {
  // 停用（逻辑删除）语义文案：不说「同时删除成绩」，也不夸大（FR-STU-04 / BR-6 / FE-15）。
  const ok = await confirmAction(
    `确认停用学生「${row.name}」？停用后该学生将无法再登录与参与选课，历史成绩与考勤记录保留。`,
    { title: '停用学生', confirmText: '停用' }
  )
  if (!ok) {
    return
  }
  try {
    await deleteStudent(row.id)
    ElMessage.success('已停用')
    await afterRemove()
  } catch {
    // 失败原因由请求层提示，列表保持原状。
  }
}

onMounted(async () => {
  await Promise.all([load(), loadOptions()])
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="学籍管理" description="维护学生学籍档案：检索、新增、编辑与停用。">
      <template #actions>
        <el-button
          v-if="userStore.isAdmin || userStore.isTeacher"
          :icon="'Upload'"
          @click="importVisible = true"
        >
          导入
        </el-button>
        <el-button
          v-if="userStore.isAdmin || userStore.isTeacher"
          :icon="'Download'"
          :loading="exporting"
          @click="handleExport"
        >
          导出
        </el-button>
        <el-button v-if="userStore.isAdmin" type="primary" :icon="'Plus'" @click="openCreate">
          新增学生
        </el-button>
      </template>
    </PageHeader>

    <div class="page-toolbar" role="search">
      <el-input
        v-model="query.keyword"
        class="toolbar-field"
        placeholder="按姓名 / 学号搜索"
        clearable
        aria-label="按姓名或学号搜索"
        :prefix-icon="'Search'"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select
        v-model="query.clazzId"
        class="toolbar-field-sm"
        placeholder="全部班级"
        clearable
        aria-label="按班级筛选"
      >
        <el-option v-for="item in clazzOptions" :key="item.id" :label="item.label" :value="item.id" />
      </el-select>
      <el-select
        v-model="query.status"
        class="toolbar-field-sm"
        placeholder="全部状态"
        clearable
        aria-label="按学籍状态筛选"
      >
        <el-option v-for="item in STUDENT_STATUS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="search">查询</el-button>
      <el-button :icon="'Refresh'" @click="reset">重置</el-button>
    </div>

    <AsyncBlock :error="error" @retry="load">
      <section class="table-scroll" role="region" aria-label="学生列表">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="studentNo" label="学号" width="130">
            <template #default="{ row }">
              <span class="mono">{{ row.studentNo }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="name" label="姓名" width="110" />
          <el-table-column label="性别" width="80" align="center">
            <template #default="{ row }">{{ dictItem(GENDER, row.gender)?.label ?? '—' }}</template>
          </el-table-column>
          <el-table-column prop="clazzName" label="班级" min-width="140" show-overflow-tooltip />
          <el-table-column prop="phone" label="手机号" width="130" />
          <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
          <el-table-column prop="enrollmentDate" label="入学日期" width="120" />
          <el-table-column label="学籍状态" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="statusMeta(row.status).tagType" size="small">{{ statusMeta(row.status).label }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right" align="center">
            <template #default="{ row }">
              <el-button link type="primary" :aria-label="`查看 ${row.name} 的档案`" @click="openDetail(row)">
                档案
              </el-button>
              <el-button
                v-if="userStore.isAdmin"
                link
                type="primary"
                :aria-label="`编辑 ${row.name}`"
                @click="openEdit(row)"
              >
                编辑
              </el-button>
              <el-button
                v-if="userStore.isAdmin"
                link
                type="danger"
                :aria-label="`停用 ${row.name}`"
                @click="handleDisable(row)"
              >
                停用
              </el-button>
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="loading"
              :filtered="hasFilter"
              empty-text="暂无学生数据"
              filtered-text="没有符合条件的学生"
              :create-text="userStore.isAdmin ? '新增学生' : undefined"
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
        aria-label="学生列表分页"
        @current-change="changePage"
        @size-change="changeSize"
      />
    </div>

    <FormDialog
      v-model="dialogVisible"
      :title="editingId ? '编辑学生' : '新增学生'"
      :design-width="640"
      :dirty="dirty"
      :saving="saving"
      @confirm="handleSubmit"
    >
      <el-form ref="formRef" v-form-a11y :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="学号" prop="studentNo" :error="studentNoServerError">
              <el-input v-model="form.studentNo" placeholder="如 20240001" @input="studentNoServerError = ''" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="姓名" prop="name">
              <el-input v-model="form.name" placeholder="请输入姓名" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="性别" prop="gender">
              <el-radio-group v-model="form.gender">
                <el-radio :value="1">男</el-radio>
                <el-radio :value="2">女</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="出生日期">
              <el-date-picker
                v-model="form.birthday"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="班级">
              <el-select v-model="form.clazzId" placeholder="请选择班级" clearable style="width: 100%">
                <el-option v-for="item in clazzOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="入学日期">
              <el-date-picker
                v-model="form.enrollmentDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" placeholder="11 位手机号" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="name@school.edu.cn" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="学籍状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option v-for="item in STUDENT_STATUS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="家庭地址">
              <el-input v-model="form.address" type="textarea" :rows="2" maxlength="200" show-word-limit />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </FormDialog>

    <ImportDialog
      v-model="importVisible"
      title="导入学生"
      :load-template="loadStudentTemplate"
      template-filename="学生导入模板"
      :upload="importStudents"
      :max-rows="1000"
      @imported="handleImported"
    />
  </div>
</template>
