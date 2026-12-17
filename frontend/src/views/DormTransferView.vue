<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  approveDormTransfer,
  cancelDormTransfer,
  createDormTransfer,
  dormBuildingOptions,
  dormRoomOptions,
  listDormBeds,
  listInResidenceStudents,
  pageDormTransfers,
  rejectDormTransfer
} from '@/api/dorm'
import { ApiError } from '@/api/request'
import { useListPage } from '@/composables/useListPage'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { confirmAction } from '@/composables/useConfirm'
import { DASH, errorMessage, formatDateTimeSecond } from '@/utils/format'
import {
  DORM_TRANSFER_STATUS,
  DORM_TRANSFER_STATUS_VALUE,
  dictItem,
  type DictItem
} from '@/utils/constants'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import ForbiddenBlock from '@/components/ForbiddenBlock.vue'
import type {
  DormBed,
  DormInResidenceOption,
  DormTransfer,
  DormTransferQuery,
  OptionItem
} from '@/types'

const transferPage = useListPage<DormTransfer, DormTransferQuery>({  createQuery: () => ({ page: 1, size: 10, status: undefined, studentKeyword: '', studentId: undefined }),
  fetcher: async (q) => {
    try {
      return await pageDormTransfers({
        page: q.page,
        size: q.size,
        status: q.status,
        studentKeyword: q.studentKeyword || undefined,
        studentId: q.studentId
      })
    } catch (err) {
      if (isForbidden(err)) {
        forbidden.value = true
      }
      throw err
    }
  }
})

/** ≤1023px（既有断点）：表单弹窗由 FormDialog 取 90vw；床位级联允许换行（AC-22）。 */
const isNarrow = useMediaQuery('(max-width: 1023px)')
const forbidden = ref(false)
const actionError = ref('')
const createSubmitError = ref('')
const decisionSubmitError = ref('')

function isForbidden(err: unknown): boolean {
  return err instanceof ApiError && err.code === 403
}

function tagType(value: number): DictItem['tagType'] {
  return dictItem(DORM_TRANSFER_STATUS, value)?.tagType ?? 'info'
}

function labelOf(row: DormTransfer): string {
  return row.statusLabel ?? dictItem(DORM_TRANSFER_STATUS, row.status)?.label ?? DASH
}

function isPending(row: DormTransfer): boolean {
  return row.status === DORM_TRANSFER_STATUS_VALUE.PENDING
}

const hasFilter = computed(
  () => transferPage.query.status !== undefined || Boolean(transferPage.query.studentKeyword)
)

// ---------------------------------------------------------------- 新建申请

const createVisible = ref(false)
const createSaving = ref(false)
const createFormRef = ref<FormInstance>()
const createForm = reactive<{ studentId?: number; toBedId?: number; reason: string }>({
  studentId: undefined,
  toBedId: undefined,
  reason: ''
})
const selectedStudent = ref<DormInResidenceOption | null>(null)
const studentOptions = ref<DormInResidenceOption[]>([])
const studentLoading = ref(false)

const buildingOptions = ref<OptionItem[]>([])
const roomOptions = ref<OptionItem[]>([])
const bedOptions = ref<DormBed[]>([])
const targetBuildingId = ref<number | undefined>(undefined)
const targetRoomId = ref<number | undefined>(undefined)

const createDirty = computed(
  () => createForm.studentId !== undefined || createForm.toBedId !== undefined
    || createForm.reason.trim() !== ''
)

const createRules: FormRules = {
  studentId: [{ required: true, message: '请选择在住学生', trigger: 'change' }],
  toBedId: [{ required: true, message: '请选择目标床位', trigger: 'change' }],
  reason: [
    { required: true, message: '请输入调宿原因', trigger: 'blur' },
    { max: 200, message: '调宿原因不能超过 200 字', trigger: 'blur' }
  ]
}

function resetTarget(): void {
  createForm.toBedId = undefined
  targetBuildingId.value = undefined
  targetRoomId.value = undefined
  buildingOptions.value = []
  roomOptions.value = []
  bedOptions.value = []
}

async function openCreate(): Promise<void> {
  createForm.studentId = undefined
  createForm.reason = ''
  createSubmitError.value = ''
  selectedStudent.value = null
  studentOptions.value = []
  resetTarget()
  createFormRef.value?.clearValidate()
  createVisible.value = true
}

async function searchStudents(keyword: string): Promise<void> {
  if (!keyword.trim()) {
    studentOptions.value = []
    return
  }
  studentLoading.value = true
  try {
    studentOptions.value = await listInResidenceStudents(keyword.trim())
  } catch {
    studentOptions.value = []
  } finally {
    studentLoading.value = false
  }
}

async function onStudentChange(studentId: number): Promise<void> {
  const student = studentOptions.value.find((item) => item.studentId === studentId) ?? null
  selectedStudent.value = student
  resetTarget()
  if (!student) {
    return
  }
  try {
    buildingOptions.value = await dormBuildingOptions(student.gender)
  } catch {
    buildingOptions.value = []
  }
}

async function onTargetBuildingChange(): Promise<void> {
  targetRoomId.value = undefined
  createForm.toBedId = undefined
  roomOptions.value = []
  bedOptions.value = []
  if (!targetBuildingId.value) {
    return
  }
  try {
    roomOptions.value = await dormRoomOptions(targetBuildingId.value, true)
  } catch {
    roomOptions.value = []
  }
}

async function onTargetRoomChange(): Promise<void> {
  createForm.toBedId = undefined
  bedOptions.value = []
  if (!targetRoomId.value) {
    return
  }
  try {
    bedOptions.value = await listDormBeds(targetRoomId.value, true)
  } catch {
    bedOptions.value = []
  }
}

async function submitCreate(): Promise<void> {
  if (createSaving.value) {
    return
  }
  const valid = await createFormRef.value?.validate().catch(() => false)
  if (!valid) {
    focusFirstInvalidField('.el-dialog')
    return
  }
  if (!createForm.studentId || !createForm.toBedId) {
    return
  }
  createSaving.value = true
  try {
    await createDormTransfer({
      studentId: createForm.studentId,
      toBedId: createForm.toBedId,
      reason: createForm.reason.trim()
    })
    ElMessage.success('调宿申请已提交')
    createVisible.value = false
    actionError.value = ''
    await transferPage.load()
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
      createVisible.value = false
    } else {
      // 409（如目标房间已被填满）保留弹窗、持久展示原因并刷新可用床位。
      createSubmitError.value = errorMessage(err, '提交失败，请重试')
      await onTargetRoomChange()
    }
  } finally {
    createSaving.value = false
  }
}

// ---------------------------------------------------------------- 审批 / 撤销

const decisionVisible = ref(false)
const decisionSaving = ref(false)
const decisionMode = ref<'approve' | 'reject'>('approve')
const decisionRow = ref<DormTransfer | null>(null)
const decisionFormRef = ref<FormInstance>()
const decisionForm = reactive<{ remark: string }>({ remark: '' })

const decisionRules = computed<FormRules>(() =>
  decisionMode.value === 'reject'
    ? { remark: [{ required: true, message: '请填写驳回意见', trigger: 'blur' }] }
    : {}
)

function openDecision(row: DormTransfer, mode: 'approve' | 'reject'): void {
  decisionRow.value = row
  decisionMode.value = mode
  decisionForm.remark = ''
  decisionSubmitError.value = ''
  decisionFormRef.value?.clearValidate()
  decisionVisible.value = true
}

async function submitDecision(): Promise<void> {
  if (decisionSaving.value) {
    return
  }
  const row = decisionRow.value
  if (!row) {
    return
  }
  const valid = await decisionFormRef.value?.validate().catch(() => false)
  if (!valid) {
    focusFirstInvalidField('.el-dialog')
    return
  }
  const remark = decisionForm.remark.trim()
  decisionSaving.value = true
  try {
    if (decisionMode.value === 'approve') {
      await approveDormTransfer(row.id, remark || undefined)
      ElMessage.success('已通过')
    } else {
      await rejectDormTransfer(row.id, remark)
      ElMessage.success('已驳回')
    }
    decisionVisible.value = false
    actionError.value = ''
    await transferPage.load()
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
      decisionVisible.value = false
    } else if (err instanceof ApiError && err.code === 409) {
      // 申请已被他人处理：关闭弹窗、刷新列表，避免界面停留在过期状态。
      decisionVisible.value = false
      actionError.value = errorMessage(err, '该申请已处理')
      await transferPage.load()
    } else {
      decisionSubmitError.value = errorMessage(err, '审批失败，请重试')
    }
  } finally {
    decisionSaving.value = false
  }
}

async function doCancel(row: DormTransfer): Promise<void> {
  const ok = await confirmAction(`确认撤销学生「${row.studentName ?? DASH}」的调宿申请？`, {
    title: '撤销申请',
    confirmText: '撤销'
  })
  if (!ok) {
    return
  }
  try {
    await cancelDormTransfer(row.id)
    ElMessage.success('已撤销')
    actionError.value = ''
    await transferPage.load()
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
    } else {
      actionError.value = errorMessage(err, '撤销失败，请重试')
      if (err instanceof ApiError && err.code === 409) {
        await transferPage.load()
      }
    }
  }
}

// ---------------------------------------------------------------- 详情

const detailVisible = ref(false)
const detailRow = ref<DormTransfer | null>(null)

function openDetail(row: DormTransfer): void {
  detailRow.value = row
  detailVisible.value = true
}

onMounted(async () => {
  await transferPage.load()
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="调宿申请" description="仅管理员可发起与审批；通过后原床位释放、新床位占用，并保留完整调宿历史。">
      <template #actions>
        <el-button :icon="'Refresh'" :loading="transferPage.loading.value" @click="transferPage.load()">刷新</el-button>
        <el-button type="primary" @click="openCreate">新建申请</el-button>
      </template>
    </PageHeader>

    <ForbiddenBlock v-if="forbidden" />
    <el-alert
      v-if="actionError && !forbidden"
      type="error"
      :closable="false"
      show-icon
      role="alert"
      aria-live="assertive"
      class="page-alert"
      :title="actionError"
    />

    <div v-if="!forbidden" class="page-toolbar" role="search">
      <el-select v-model="transferPage.query.status" class="toolbar-field-sm" placeholder="全部状态" clearable
        aria-label="按调宿状态筛选" @change="transferPage.search()">
        <el-option v-for="item in DORM_TRANSFER_STATUS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-input v-model="transferPage.query.studentKeyword" class="toolbar-field" placeholder="学号 / 姓名" clearable
        aria-label="按学号或姓名搜索" @keyup.enter="transferPage.search()" />
      <el-button type="primary" @click="transferPage.search()">查询</el-button>
      <el-button @click="transferPage.reset()">重置</el-button>
    </div>

    <AsyncBlock v-if="!forbidden" :loading="transferPage.loading.value" :error="transferPage.error.value" @retry="transferPage.load()">
      <TableEmpty v-if="transferPage.list.value.length === 0" :filtered="hasFilter"
        empty-text="暂无调宿申请" filtered-text="没有符合条件的申请" create-text="新建申请"
        @clear="transferPage.reset()" @create="openCreate" />
      <template v-else>
        <section class="table-scroll" role="region" tabindex="0" aria-label="调宿申请列表，可横向滚动">
          <el-table :data="transferPage.list.value" row-key="id" stripe>
          <el-table-column label="学生" min-width="140">
            <template #default="{ row }">{{ row.studentName ?? DASH }}（{{ row.studentNo ?? DASH }}）</template>
          </el-table-column>
          <el-table-column prop="clazzName" label="班级" min-width="120" />
          <el-table-column prop="fromBedLabel" label="原床位" min-width="120" />
          <el-table-column prop="toBedLabel" label="目标床位" min-width="120" />
          <el-table-column prop="reason" label="原因" min-width="160" show-overflow-tooltip />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="tagType(row.status)" effect="plain">{{ labelOf(row) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="applicantName" label="申请人" width="110" />
          <el-table-column label="申请时间" min-width="160">
            <template #default="{ row }">{{ formatDateTimeSecond(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作人" width="110">
            <template #default="{ row }">{{ row.approverName ?? DASH }}</template>
          </el-table-column>
          <el-table-column label="操作时间" min-width="160">
            <template #default="{ row }">{{ formatDateTimeSecond(row.approvedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <template v-if="isPending(row)">
                <el-button link type="success" :aria-label="`通过 ${row.studentName ?? ''} 的调宿申请`"
                  @click="openDecision(row, 'approve')">通过</el-button>
                <el-button link type="danger" :aria-label="`驳回 ${row.studentName ?? ''} 的调宿申请`"
                  @click="openDecision(row, 'reject')">驳回</el-button>
                <el-button link type="warning" :aria-label="`撤销 ${row.studentName ?? ''} 的调宿申请`"
                  @click="doCancel(row)">撤销</el-button>
              </template>
              <el-button link type="primary" :aria-label="`查看 ${row.studentName ?? ''} 的调宿申请详情`"
                @click="openDetail(row)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>
        </section>
        <div class="pagination-bar">
          <el-pagination v-model:current-page="transferPage.query.page" v-model:page-size="transferPage.query.size"
            :total="transferPage.total.value" :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next, jumper" background aria-label="调宿申请分页"
            @current-change="transferPage.changePage" @size-change="transferPage.changeSize" />
        </div>
      </template>
    </AsyncBlock>

    <FormDialog v-if="!forbidden" v-model="createVisible" title="新建调宿申请" :design-width="560" :dirty="createDirty"
      :saving="createSaving" confirm-text="提交申请" @confirm="submitCreate"
      @closed="createSubmitError = ''">
      <el-alert v-if="createSubmitError" type="error" :closable="false" show-icon role="alert"
        aria-live="assertive" class="form-alert" :title="createSubmitError" />
      <el-form ref="createFormRef" v-form-a11y :model="createForm" :rules="createRules" label-width="90px">
        <el-form-item label="在住学生" prop="studentId">
          <el-select v-model="createForm.studentId" placeholder="输入学号或姓名搜索" filterable remote
            :remote-method="searchStudents" :loading="studentLoading" style="width: 100%"
            @change="onStudentChange">
            <el-option v-for="item in studentOptions" :key="item.studentId"
              :label="`${item.studentName}（${item.studentNo}）${item.clazzName ?? ''} · ${item.bedLabel ?? ''}`"
              :value="item.studentId" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="selectedStudent" label="当前床位">
          <span>{{ selectedStudent.bedLabel ?? DASH }}</span>
        </el-form-item>
        <el-form-item label="目标楼栋">
          <el-select v-model="targetBuildingId" placeholder="选择楼栋" filterable
            :disabled="!selectedStudent" style="width: 100%" @change="onTargetBuildingChange">
            <el-option v-for="item in buildingOptions" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标房间">
          <el-select v-model="targetRoomId" placeholder="选择有空闲床位的房间" filterable
            :disabled="!targetBuildingId" style="width: 100%" @change="onTargetRoomChange">
            <el-option v-for="item in roomOptions" :key="item.id"
              :label="`${item.label}（${item.extra ?? ''}）`" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标床位" prop="toBedId">
          <el-select v-model="createForm.toBedId" placeholder="选择空闲床位" filterable
            :disabled="!targetRoomId" style="width: 100%">
            <el-option v-for="item in bedOptions" :key="item.id"
              :label="selectedStudent && item.id === selectedStudent.bedId
                ? `${item.bedNo} 号床（当前床位，不可选择）`
                : `${item.bedNo} 号床`"
              :value="item.id" :disabled="Boolean(selectedStudent && item.id === selectedStudent.bedId)" />
          </el-select>
        </el-form-item>
        <el-form-item label="调宿原因" prop="reason">
          <el-input v-model="createForm.reason" type="textarea" :rows="3" maxlength="200" show-word-limit
            placeholder="请填写调宿原因（必填，≤200 字）" />
        </el-form-item>
        <p class="form-hint">提示：满员房间不能直接换床；若目标房间已满，可先办理退宿再分配。</p>
      </el-form>
    </FormDialog>

    <FormDialog v-if="!forbidden" v-model="decisionVisible"
      :title="decisionMode === 'approve' ? '通过调宿申请' : '驳回调宿申请'" :design-width="480"
      :saving="decisionSaving" :confirm-text="decisionMode === 'approve' ? '确认通过' : '确认驳回'"
      @confirm="submitDecision" @closed="decisionSubmitError = ''">
      <el-alert v-if="decisionSubmitError" type="error" :closable="false" show-icon role="alert"
        aria-live="assertive" class="form-alert" :title="decisionSubmitError" />
      <el-form ref="decisionFormRef" v-form-a11y :model="decisionForm" :rules="decisionRules" label-width="80px">
        <el-form-item label="学生">
          <span>{{ decisionRow?.studentName ?? DASH }}（{{ decisionRow?.studentNo ?? DASH }}）</span>
        </el-form-item>
        <el-form-item label="床位">
          <span>{{ decisionRow?.fromBedLabel ?? DASH }} → {{ decisionRow?.toBedLabel ?? DASH }}</span>
        </el-form-item>
        <el-form-item :label="decisionMode === 'approve' ? '审批意见' : '驳回意见'" prop="remark">
          <el-input v-model="decisionForm.remark" type="textarea" :rows="3" maxlength="200" show-word-limit
            :placeholder="decisionMode === 'approve' ? '选填' : '必填，请说明驳回原因'" />
        </el-form-item>
      </el-form>
    </FormDialog>

    <el-dialog v-if="!forbidden" v-model="detailVisible" :width="isNarrow ? '92%' : '560px'">
      <template #header="{ titleId }">
        <h2 :id="titleId" class="detail-title">调宿申请详情</h2>
      </template>
      <el-descriptions v-if="detailRow" :column="1" border size="small">
        <el-descriptions-item label="学生">{{ detailRow.studentName ?? DASH }}（{{ detailRow.studentNo ?? DASH }}）</el-descriptions-item>
        <el-descriptions-item label="班级">{{ detailRow.clazzName ?? DASH }}</el-descriptions-item>
        <el-descriptions-item label="原床位">{{ detailRow.fromBedLabel ?? DASH }}</el-descriptions-item>
        <el-descriptions-item label="目标床位">{{ detailRow.toBedLabel ?? DASH }}</el-descriptions-item>
        <el-descriptions-item label="原因">{{ detailRow.reason ?? DASH }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ labelOf(detailRow) }}</el-descriptions-item>
        <el-descriptions-item label="申请人">{{ detailRow.applicantName ?? DASH }}</el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ formatDateTimeSecond(detailRow.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="操作人">{{ detailRow.approverName ?? DASH }}</el-descriptions-item>
        <el-descriptions-item label="操作时间">{{ formatDateTimeSecond(detailRow.approvedAt) }}</el-descriptions-item>
        <el-descriptions-item label="审批意见">{{ detailRow.approveRemark ?? DASH }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-alert,
.form-alert {
  margin-bottom: 12px;
}

.detail-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
}

.form-hint {
  margin: 0;
  color: #909399;
  font-size: 12px;
}
</style>
