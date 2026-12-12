<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { approveLeave, pageLeaves, rejectLeave } from '@/api/leave'
import { classOptions } from '@/api/clazz'
import { studentOptions } from '@/api/student'
import { useListPage } from '@/composables/useListPage'
import { confirmAction } from '@/composables/useConfirm'
import { errorMessage, formatDateTime, DASH } from '@/utils/format'
import { dictItem, type DictItem } from '@/utils/constants'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { Leave, OptionItem } from '@/types'

/**
 * 请假状态字典（后端 leave_request.status / DictUtil.leaveStatus）：
 * 0 待审批 / 1 已通过 / 2 已驳回 / 3 已撤销。优先使用服务端 statusLabel。
 * 注意状态码与后端一一对应，错位会让待审批申请显示成「已处理」而无法审批。
 */
const LEAVE_STATUS: DictItem[] = [
  { value: 0, label: '待审批', tagType: 'warning' },
  { value: 1, label: '已通过', tagType: 'success' },
  { value: 2, label: '已驳回', tagType: 'danger' },
  { value: 3, label: '已撤销', tagType: 'info' }
]

/** 待审批状态码（后端 LeaveServiceImpl.STATUS_PENDING），仅该状态可审批。 */
const PENDING = 0

interface LeaveListQuery {
  page: number
  size: number
  status?: number
  clazzId?: number
  studentId?: number
}

const {
  query,
  list,
  total,
  loading,
  error,
  load,
  search,
  reset,
  changePage,
  changeSize
} = useListPage<Leave, LeaveListQuery>({
  createQuery: () => ({ page: 1, size: 10, status: undefined, clazzId: undefined, studentId: undefined }),
  fetcher: (q) =>
    pageLeaves({
      page: q.page,
      size: q.size,
      status: q.status,
      clazzId: q.clazzId,
      studentId: q.studentId
    })
})

const clazzes = ref<OptionItem[]>([])
const students = ref<OptionItem[]>([])
const studentLoading = ref(false)

const dialogVisible = ref(false)
const dialogMode = ref<'approve' | 'reject'>('approve')
const currentRow = ref<Leave | null>(null)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<{ remark: string }>({ remark: '' })
let snapshot = JSON.stringify(form)

const hasFilter = computed(() =>
  Boolean(query.status || query.clazzId || query.studentId)
)

const dirty = computed(() => JSON.stringify(form) !== snapshot)

const dialogTitle = computed(() => (dialogMode.value === 'approve' ? '通过请假申请' : '驳回请假申请'))

const rules = computed<FormRules>(() =>
  dialogMode.value === 'reject'
    ? { remark: [{ required: true, message: '请输入驳回意见', trigger: 'blur' }] }
    : {}
)

function statusLabel(row: Leave): string {
  return row.statusLabel ?? dictItem(LEAVE_STATUS, row.status)?.label ?? DASH
}

function statusTagType(row: Leave): DictItem['tagType'] {
  return dictItem(LEAVE_STATUS, row.status)?.tagType ?? 'info'
}

function courseText(row: Leave): string {
  if (row.courseName) {
    return row.courseName
  }
  return row.courseId ? DASH : '全部课程'
}

function leaveRange(row: Leave): string {
  return `${formatDateTime(row.startTime)} ~ ${formatDateTime(row.endTime)}`
}

async function loadRefs(): Promise<void> {
  try {
    const [clazzList] = await Promise.all([classOptions(), onStudentSearch('')])
    clazzes.value = clazzList
  } catch {
    // 选项加载失败不阻断列表主流程
  }
}

async function onStudentSearch(keyword: string): Promise<void> {
  studentLoading.value = true
  try {
    students.value = await studentOptions(keyword || undefined)
  } catch {
    students.value = []
  } finally {
    studentLoading.value = false
  }
}

function openDialog(row: Leave, mode: 'approve' | 'reject'): void {
  currentRow.value = row
  dialogMode.value = mode
  form.remark = ''
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

async function handleSubmit(): Promise<void> {
  if (submitting.value) {
    return
  }
  const row = currentRow.value
  if (!row) {
    return
  }
  submitting.value = true
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    submitting.value = false
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  const isApprove = dialogMode.value === 'approve'
  const actionText = isApprove ? '通过' : '驳回'
  const remark = form.remark.trim()
  const ok = await confirmAction(
    `确认${actionText}学生「${row.studentName ?? DASH}」的请假申请？`,
    { title: `${actionText}请假`, confirmText: actionText, type: 'warning' }
  )
  if (!ok) {
    submitting.value = false
    return
  }
  try {
    if (isApprove) {
      await approveLeave(row.id, remark || undefined)
    } else {
      await rejectLeave(row.id, remark)
    }
    ElMessage.success(`${actionText}成功`)
    dialogVisible.value = false
    await load()
  } catch {
    // 服务端原因已提示，保留弹窗与已填内容
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await Promise.all([load(), loadRefs()])
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="请假审批" description="查看学生请假申请并通过或驳回；审批范围由服务端按所授课程 / 班主任班级校验。">
      <template #actions>
        <el-button :icon="'Refresh'" :loading="loading" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <div class="page-toolbar" role="search">
      <el-select
        v-model="query.status"
        class="toolbar-field-sm"
        placeholder="全部状态"
        clearable
        aria-label="按请假状态筛选"
        @change="search"
      >
        <el-option v-for="item in LEAVE_STATUS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select
        v-model="query.clazzId"
        class="toolbar-field-sm"
        placeholder="全部班级"
        clearable
        filterable
        aria-label="按班级筛选"
        @change="search"
      >
        <el-option v-for="item in clazzes" :key="item.id" :label="item.label" :value="item.id" />
      </el-select>
      <el-select
        v-model="query.studentId"
        class="toolbar-field-sm"
        placeholder="按学号 / 姓名"
        clearable
        filterable
        remote
        :remote-method="onStudentSearch"
        :loading="studentLoading"
        aria-label="按学生筛选"
        @change="search"
      >
        <el-option v-for="item in students" :key="item.id" :label="item.label" :value="item.id" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="search">查询</el-button>
      <el-button :icon="'Refresh'" @click="reset">重置</el-button>
    </div>

    <AsyncBlock :error="error" @retry="load">
      <section class="table-scroll" role="region" aria-label="请假申请列表">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="studentName" label="学生" width="110">
            <template #default="{ row }">{{ row.studentName ?? DASH }}</template>
          </el-table-column>
          <el-table-column prop="studentNo" label="学号" width="140">
            <template #default="{ row }">
              <span class="mono">{{ row.studentNo ?? DASH }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="clazzName" label="班级" min-width="130">
            <template #default="{ row }">{{ row.clazzName ?? DASH }}</template>
          </el-table-column>
          <el-table-column label="课程" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ courseText(row) }}</template>
          </el-table-column>
          <el-table-column label="起止时间" min-width="220">
            <template #default="{ row }">{{ leaveRange(row) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="事由" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ row.reason || DASH }}</template>
          </el-table-column>
          <el-table-column label="状态" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="statusTagType(row)" size="small" effect="plain">{{ statusLabel(row) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="提交时间" width="160">
            <template #default="{ row }">
              <span class="mono">{{ formatDateTime(row.createdAt) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="审批人" width="110">
            <template #default="{ row }">{{ row.approverName || DASH }}</template>
          </el-table-column>
          <el-table-column label="审批意见" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">{{ row.approveRemark || DASH }}</template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right" align="center">
            <template #default="{ row }">
              <template v-if="row.status === PENDING">
                <el-button
                  link
                  type="primary"
                  :aria-label="`通过 ${row.studentName ?? ''} 的请假申请`"
                  @click="openDialog(row, 'approve')"
                >
                  通过
                </el-button>
                <el-button
                  link
                  type="danger"
                  :aria-label="`驳回 ${row.studentName ?? ''} 的请假申请`"
                  @click="openDialog(row, 'reject')"
                >
                  驳回
                </el-button>
              </template>
              <span v-else class="text-muted">已处理</span>
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="loading"
              :filtered="hasFilter"
              empty-text="暂无请假申请"
              filtered-text="没有符合条件的请假申请"
              @clear="reset"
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
        aria-label="请假申请分页"
        @current-change="changePage"
        @size-change="changeSize"
      />
    </div>

    <FormDialog
      v-model="dialogVisible"
      :title="dialogTitle"
      :design-width="560"
      :dirty="dirty"
      :saving="submitting"
      :confirm-text="dialogMode === 'approve' ? '通过' : '驳回'"
      @confirm="handleSubmit"
    >
      <el-form ref="formRef" v-form-a11y :model="form" :rules="rules" label-width="90px">
        <el-form-item label="学生">
          <span>{{ currentRow?.studentName ?? DASH }}（{{ currentRow?.studentNo ?? DASH }}）</span>
        </el-form-item>
        <el-form-item label="课程">
          <span>{{ currentRow ? courseText(currentRow) : DASH }}</span>
        </el-form-item>
        <el-form-item label="起止时间">
          <span>{{ currentRow ? leaveRange(currentRow) : DASH }}</span>
        </el-form-item>
        <el-form-item label="事由">
          <span class="leave-reason">{{ currentRow?.reason || DASH }}</span>
        </el-form-item>
        <el-form-item label="审批意见" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            :placeholder="dialogMode === 'approve' ? '可选，填写后将记录为审批意见' : '必填，请说明驳回原因'"
          />
        </el-form-item>
      </el-form>
    </FormDialog>
  </div>
</template>

<style scoped>
.leave-reason {
  white-space: pre-wrap;
  word-break: break-word;
}
</style>
