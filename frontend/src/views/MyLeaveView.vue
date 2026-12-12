<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { cancelLeave, myLeaves, submitLeave } from '@/api/leave'
import { courseOptions } from '@/api/course'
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
 * 注意状态码与后端一一对应，错位会让待审批申请的「撤销」按钮显示不出来。
 */
const LEAVE_STATUS: DictItem[] = [
  { value: 0, label: '待审批', tagType: 'warning' },
  { value: 1, label: '已通过', tagType: 'success' },
  { value: 2, label: '已驳回', tagType: 'danger' },
  { value: 3, label: '已撤销', tagType: 'info' }
]

/** 待审批状态码（后端 LeaveServiceImpl.STATUS_PENDING），仅该状态可撤销。 */
const PENDING = 0

interface LeaveFormModel {
  courseId?: number
  startTime: string
  endTime: string
  reason: string
}

function emptyForm(): LeaveFormModel {
  return { courseId: undefined, startTime: '', endTime: '', reason: '' }
}

const courses = ref<OptionItem[]>([])
const list = ref<Leave[]>([])
const loading = ref(false)
const error = ref('')

const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<LeaveFormModel>(emptyForm())
let snapshot = JSON.stringify(form)

const dirty = computed(() => JSON.stringify(form) !== snapshot)

const rules: FormRules = {
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [
    { required: true, message: '请选择结束时间', trigger: 'change' },
    {
      validator: (_rule: unknown, value: string, callback: (error?: string | Error) => void) => {
        if (!value || !form.startTime) {
          callback()
          return
        }
        if (value <= form.startTime) {
          callback(new Error('结束时间必须晚于开始时间'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ],
  reason: [{ required: true, message: '请输入请假事由', trigger: 'blur' }]
}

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

async function loadCourses(): Promise<void> {
  try {
    courses.value = await courseOptions()
  } catch {
    courses.value = []
  }
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    list.value = await myLeaves()
  } catch (err) {
    error.value = errorMessage(err, '请假记录加载失败，请重试')
    list.value = []
  } finally {
    loading.value = false
  }
}

function openCreate(): void {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

async function handleSubmit(): Promise<void> {
  if (submitting.value) {
    return
  }
  submitting.value = true
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    submitting.value = false
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  try {
    await submitLeave({
      courseId: form.courseId,
      startTime: form.startTime,
      endTime: form.endTime,
      reason: form.reason.trim()
    })
    ElMessage.success('请假申请已提交，等待审批')
    dialogVisible.value = false
    await load()
  } catch {
    // 服务端原因已提示，保留弹窗与已填内容
  } finally {
    submitting.value = false
  }
}

async function handleCancel(row: Leave): Promise<void> {
  const ok = await confirmAction(`确认撤销对「${courseText(row)}」的请假申请？`, {
    title: '撤销申请',
    confirmText: '撤销申请',
    type: 'warning'
  })
  if (!ok) {
    return
  }
  try {
    await cancelLeave(row.id)
    ElMessage.success('已撤销申请')
    await load()
  } catch (err) {
    ElMessage.error(errorMessage(err, '撤销失败，请重试'))
  }
}

onMounted(async () => {
  await Promise.all([load(), loadCourses()])
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="我的请假" description="提交请假申请并跟踪审批状态；待审批状态可撤销。">
      <template #actions>
        <el-button type="primary" :icon="'Plus'" @click="openCreate">提交请假申请</el-button>
        <el-button :icon="'Refresh'" :loading="loading" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <AsyncBlock :error="error" @retry="load">
      <section class="table-scroll" role="region" aria-label="我的请假记录">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column label="课程" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">{{ courseText(row) }}</template>
          </el-table-column>
          <el-table-column label="起止时间" min-width="230">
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
          <el-table-column label="审批意见" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">{{ row.approveRemark || DASH }}</template>
          </el-table-column>
          <el-table-column label="提交时间" width="160">
            <template #default="{ row }">
              <span class="mono">{{ formatDateTime(row.createdAt) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right" align="center">
            <template #default="{ row }">
              <el-button
                v-if="row.status === PENDING"
                link
                type="danger"
                :aria-label="`撤销对 ${courseText(row)} 的请假申请`"
                @click="handleCancel(row)"
              >
                撤销
              </el-button>
              <span v-else class="text-muted">—</span>
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="loading"
              empty-text="暂无请假记录，可点击「提交请假申请」"
              create-text="提交请假申请"
              @create="openCreate"
            />
          </template>
        </el-table>
      </section>
    </AsyncBlock>

    <FormDialog
      v-model="dialogVisible"
      title="提交请假申请"
      :design-width="560"
      :dirty="dirty"
      :saving="submitting"
      confirm-text="提交申请"
      @confirm="handleSubmit"
    >
      <el-form ref="formRef" v-form-a11y :model="form" :rules="rules" label-width="90px">
        <el-form-item label="课程" prop="courseId">
          <el-select
            v-model="form.courseId"
            placeholder="不选表示全部课程"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option v-for="item in courses" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="开始时间" prop="startTime">
          <el-date-picker
            v-model="form.startTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="选择开始时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="结束时间" prop="endTime">
          <el-date-picker
            v-model="form.endTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="选择结束时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="请假事由" prop="reason">
          <el-input
            v-model="form.reason"
            type="textarea"
            :rows="4"
            maxlength="200"
            show-word-limit
            placeholder="请简要说明请假事由"
          />
        </el-form-item>
      </el-form>
    </FormDialog>
  </div>
</template>
