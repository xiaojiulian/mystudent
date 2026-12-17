<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  assignDormBed,
  checkoutDormAssignment,
  dormBuildingOptions,
  dormRoomOptions,
  getStudentDormHistory,
  listDormBeds,
  pageAvailableStudents,
  pageDormAssignments
} from '@/api/dorm'
import { classOptions } from '@/api/clazz'
import { ApiError } from '@/api/request'
import { useListPage } from '@/composables/useListPage'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { confirmAction } from '@/composables/useConfirm'
import { DASH, errorMessage, formatDateTimeSecond } from '@/utils/format'
import {
  DORM_ASSIGNMENT_STATUS,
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
  DormAssignment,
  DormAssignmentQuery,
  DormBed,
  DormStudentAssign,
  DormStudentHistory,
  DormStudentQuery,
  OptionItem
} from '@/types'

const activeTab = ref('students')

/** ≤1023px（既有断点）：历史抽屉占满可用宽度（AC-22）。 */
const isNarrow = useMediaQuery('(max-width: 1023px)')
const forbidden = ref(false)
const actionError = ref('')
const assignSubmitError = ref('')

function isForbidden(err: unknown): boolean {
  return err instanceof ApiError && err.code === 403
}

function tagType(value: number): DictItem['tagType'] {
  return dictItem(DORM_ASSIGNMENT_STATUS, value)?.tagType ?? 'info'
}

function labelOf(row: DormAssignment): string {
  return row.statusLabel ?? dictItem(DORM_ASSIGNMENT_STATUS, row.status)?.label ?? DASH
}

// ---------------------------------------------------------------- 学生检索

const clazzes = ref<OptionItem[]>([])

const studentPage = useListPage<DormStudentAssign, DormStudentQuery>({
  createQuery: () => ({ page: 1, size: 10, keyword: '', clazzId: undefined, onlyUnassigned: true }),
  fetcher: async (q) => {
    try {
      return await pageAvailableStudents({
        page: q.page,
        size: q.size,
        keyword: q.keyword || undefined,
        clazzId: q.clazzId,
        onlyUnassigned: q.onlyUnassigned
      })
    } catch (err) {
      if (isForbidden(err)) {
        forbidden.value = true
      }
      throw err
    }
  }
})

const studentHasFilter = computed(
  () => Boolean(studentPage.query.keyword) || studentPage.query.clazzId !== undefined
)

async function loadClazzes(): Promise<void> {
  try {
    clazzes.value = await classOptions()
  } catch {
    clazzes.value = []
  }
}

// ---------------------------------------------------------------- 分配弹窗

const assignVisible = ref(false)
const assignSaving = ref(false)
const assignStudent = ref<DormStudentAssign | null>(null)
const buildingOptions = ref<OptionItem[]>([])
const roomOptions = ref<OptionItem[]>([])
const bedOptions = ref<DormBed[]>([])
const assignForm = reactive<{ buildingId?: number; roomId?: number; bedId?: number }>({
  buildingId: undefined,
  roomId: undefined,
  bedId: undefined
})
const assignFormRef = ref<FormInstance>()

/** 三级级联均为必填：校验失败时错误文案持久可见，并聚焦首个无效字段（AC-22 / FR-A11Y-04）。 */
const assignRules: FormRules = {
  buildingId: [{ required: true, message: '请选择楼栋', trigger: 'change' }],
  roomId: [{ required: true, message: '请选择房间', trigger: 'change' }],
  bedId: [{ required: true, message: '请选择空闲床位', trigger: 'change' }]
}

const assignDirty = computed(
  () => assignForm.buildingId !== undefined
    || assignForm.roomId !== undefined
    || assignForm.bedId !== undefined
)

async function openAssign(row: DormStudentAssign): Promise<void> {
  if (row.assigned) {
    return
  }
  assignStudent.value = row
  assignSubmitError.value = ''
  assignForm.buildingId = undefined
  assignForm.roomId = undefined
  assignForm.bedId = undefined
  assignFormRef.value?.clearValidate()
  roomOptions.value = []
  bedOptions.value = []
  buildingOptions.value = []
  assignVisible.value = true
  try {
    buildingOptions.value = await dormBuildingOptions(row.gender)
  } catch {
    buildingOptions.value = []
  }
}

async function onBuildingChange(): Promise<void> {
  assignForm.roomId = undefined
  assignForm.bedId = undefined
  roomOptions.value = []
  bedOptions.value = []
  if (!assignForm.buildingId) {
    return
  }
  try {
    roomOptions.value = await dormRoomOptions(assignForm.buildingId, true)
  } catch {
    roomOptions.value = []
  }
}

async function onRoomChange(): Promise<void> {
  assignForm.bedId = undefined
  bedOptions.value = []
  if (!assignForm.roomId) {
    return
  }
  try {
    bedOptions.value = await listDormBeds(assignForm.roomId, true)
  } catch {
    bedOptions.value = []
  }
}

async function submitAssign(): Promise<void> {
  if (assignSaving.value) {
    return
  }
  const valid = await assignFormRef.value?.validate().catch(() => false)
  if (!valid) {
    focusFirstInvalidField('.el-dialog')
    return
  }
  const student = assignStudent.value
  const bedId = assignForm.bedId
  if (!student || !bedId) {
    focusFirstInvalidField('.el-dialog')
    return
  }
  const ok = await confirmAction(
    `确认将学生「${student.studentName}」分配到所选床位？`,
    { title: '分配宿舍', confirmText: '分配' }
  )
  if (!ok) {
    return
  }
  assignSaving.value = true
  try {
    await assignDormBed({ studentId: student.studentId, bedId })
    ElMessage.success('分配成功')
    assignVisible.value = false
    actionError.value = ''
    await Promise.all([studentPage.load(), assignmentPage.load()])
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
      assignVisible.value = false
    } else {
      // 409 时保留弹窗、持久展示原因，并刷新床位选项。
      assignSubmitError.value = errorMessage(err, '分配失败，请重试')
      await onRoomChange()
    }
  } finally {
    assignSaving.value = false
  }
}

// ---------------------------------------------------------------- 在住记录

const assignmentPage = useListPage<DormAssignment, DormAssignmentQuery>({
  createQuery: () => ({
    page: 1,
    size: 10,
    studentKeyword: '',
    buildingId: undefined,
    roomId: undefined,
    status: 1
  }),
  fetcher: async (q) => {
    try {
      return await pageDormAssignments({
        page: q.page,
        size: q.size,
        studentKeyword: q.studentKeyword || undefined,
        buildingId: q.buildingId,
        roomId: q.roomId,
        status: q.status
      })
    } catch (err) {
      if (isForbidden(err)) {
        forbidden.value = true
      }
      throw err
    }
  }
})

const assignmentBuildingOptions = ref<OptionItem[]>([])
/** 默认只看「在住」（status=1），属默认视图而非用户筛选，空态仍应显示「暂无住宿记录」。 */
const assignmentHasFilter = computed(
  () => Boolean(assignmentPage.query.studentKeyword)
    || assignmentPage.query.buildingId !== undefined
    || assignmentPage.query.roomId !== undefined
    || (assignmentPage.query.status !== undefined && assignmentPage.query.status !== 1)
)

async function loadAssignmentBuildings(): Promise<void> {
  try {
    assignmentBuildingOptions.value = await dormBuildingOptions()
  } catch {
    assignmentBuildingOptions.value = []
  }
}

async function checkout(row: DormAssignment): Promise<void> {
  const ok = await confirmAction(
    `确认办理「${row.studentName ?? DASH}」退宿？床位将释放，在途待审批调宿申请会一并撤销。`,
    { title: '办理退宿', confirmText: '退宿' }
  )
  if (!ok) {
    return
  }
  try {
    await checkoutDormAssignment(row.id)
    ElMessage.success('退宿成功')
    actionError.value = ''
    await Promise.all([assignmentPage.afterRemove(), studentPage.load()])
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
    } else {
      actionError.value = errorMessage(err, '退宿失败，请重试')
    }
  }
}

// ---------------------------------------------------------------- 历史抽屉

const historyVisible = ref(false)
const historyLoading = ref(false)
const historyError = ref('')
const history = ref<DormStudentHistory | null>(null)
const historyTitleRef = ref<HTMLElement | null>(null)
const historyStudentId = ref<number | null>(null)
let historyTrigger: HTMLElement | null = null

async function openHistory(studentId: number): Promise<void> {
  historyTrigger = document.activeElement instanceof HTMLElement ? document.activeElement : null
  historyStudentId.value = studentId
  historyVisible.value = true
  historyLoading.value = true
  historyError.value = ''
  history.value = null
  try {
    history.value = await getStudentDormHistory(studentId)
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
      historyVisible.value = false
    } else {
      historyError.value = errorMessage(err, '历史记录加载失败，请重试')
    }
  } finally {
    historyLoading.value = false
  }
}

function onHistoryOpened(): void {
  historyTitleRef.value?.focus()
}

function onHistoryClosed(): void {
  historyTrigger?.focus()
  historyTrigger = null
}

function reloadHistory(): void {
  if (historyStudentId.value) {
    void openHistory(historyStudentId.value)
  }
}

onMounted(async () => {
  await Promise.all([
    studentPage.load(),
    assignmentPage.load(),
    loadClazzes(),
    loadAssignmentBuildings()
  ])
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="宿舍分配" description="仅在读且未分配的学生可分配宿舍；退宿后床位自动释放，历史记录保留。">
      <template #actions>
        <el-button :icon="'Refresh'" :loading="studentPage.loading.value || assignmentPage.loading.value"
          @click="activeTab === 'students' ? studentPage.load() : assignmentPage.load()">刷新</el-button>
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

    <el-tabs v-if="!forbidden" v-model="activeTab">
      <el-tab-pane label="学生分配" name="students">
        <div class="page-toolbar" role="search">
          <el-input v-model="studentPage.query.keyword" class="toolbar-field" placeholder="学号 / 姓名" clearable
            aria-label="按学号或姓名搜索学生" @keyup.enter="studentPage.search()" />
          <el-select v-model="studentPage.query.clazzId" class="toolbar-field-sm" placeholder="全部班级" clearable
            filterable aria-label="按班级筛选" @change="studentPage.search()">
            <el-option v-for="item in clazzes" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
          <el-checkbox v-model="studentPage.query.onlyUnassigned" @change="studentPage.search()">
            仅看未分配
          </el-checkbox>
          <el-button type="primary" @click="studentPage.search()">查询</el-button>
          <el-button @click="studentPage.reset()">重置</el-button>
        </div>

        <AsyncBlock :loading="studentPage.loading.value" :error="studentPage.error.value" @retry="studentPage.load()">
          <TableEmpty v-if="studentPage.list.value.length === 0" :filtered="studentHasFilter"
            empty-text="暂无可分配学生（仅在读且未分配）" filtered-text="没有符合条件的学生"
            @clear="studentPage.reset()" />
          <template v-else>
            <section class="table-scroll" role="region" tabindex="0" aria-label="学生分配列表，可横向滚动">
              <el-table :data="studentPage.list.value" row-key="studentId" stripe>
              <el-table-column prop="studentNo" label="学号" width="130" />
              <el-table-column prop="studentName" label="姓名" width="110" />
              <el-table-column label="性别" width="70">
                <template #default="{ row }">{{ row.genderLabel ?? (row.gender === 1 ? '男' : '女') }}</template>
              </el-table-column>
              <el-table-column prop="clazzName" label="班级" min-width="130" />
              <el-table-column label="学籍状态" width="100">
                <template #default="{ row }">{{ row.studentStatusLabel ?? DASH }}</template>
              </el-table-column>
              <el-table-column label="是否已分配" width="110">
                <template #default="{ row }">{{ row.assigned ? '已分配' : '未分配' }}</template>
              </el-table-column>
              <el-table-column label="所在床位" min-width="160">
                <template #default="{ row }">{{ row.bedLabel ?? DASH }}</template>
              </el-table-column>
              <el-table-column label="操作" width="180" fixed="right">
                <template #default="{ row }">
                  <el-tooltip :disabled="!row.assigned" content="该学生已有在住床位">
                    <span>
                      <el-button link type="primary" :disabled="row.assigned"
                        :aria-label="row.assigned ? `为 ${row.studentName} 分配床位（该学生已有在住床位）` : `为 ${row.studentName} 分配床位`"
                        @click="openAssign(row)">分配</el-button>
                    </span>
                  </el-tooltip>
                  <el-button link type="primary" :aria-label="`查看 ${row.studentName} 的宿舍历史`"
                    @click="openHistory(row.studentId)">历史</el-button>
                </template>
              </el-table-column>
              </el-table>
            </section>
            <div class="pagination-bar">
              <el-pagination v-model:current-page="studentPage.query.page" v-model:page-size="studentPage.query.size"
                :total="studentPage.total.value" :page-sizes="[10, 20, 50]"
                layout="total, sizes, prev, pager, next, jumper" background aria-label="学生列表分页"
                @current-change="studentPage.changePage" @size-change="studentPage.changeSize" />
            </div>
          </template>
        </AsyncBlock>
      </el-tab-pane>

      <el-tab-pane label="在住记录" name="assignments">
        <div class="page-toolbar" role="search">
          <el-input v-model="assignmentPage.query.studentKeyword" class="toolbar-field" placeholder="学号 / 姓名"
            clearable aria-label="按学号或姓名搜索住宿记录" @keyup.enter="assignmentPage.search()" />
          <el-select v-model="assignmentPage.query.buildingId" class="toolbar-field-sm" placeholder="全部楼栋" clearable
            aria-label="按楼栋筛选" @change="assignmentPage.search()">
            <el-option v-for="item in assignmentBuildingOptions" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
          <el-select v-model="assignmentPage.query.status" class="toolbar-field-sm" placeholder="全部状态" clearable
            aria-label="按住宿状态筛选" @change="assignmentPage.search()">
            <el-option v-for="item in DORM_ASSIGNMENT_STATUS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <el-button type="primary" @click="assignmentPage.search()">查询</el-button>
          <el-button @click="assignmentPage.reset()">重置</el-button>
        </div>

        <AsyncBlock :loading="assignmentPage.loading.value" :error="assignmentPage.error.value"
          @retry="assignmentPage.load()">
          <TableEmpty v-if="assignmentPage.list.value.length === 0" :filtered="assignmentHasFilter"
            empty-text="暂无住宿记录" filtered-text="没有符合条件的住宿记录" create-text="去分配"
            @clear="assignmentPage.reset()" @create="activeTab = 'students'" />
          <template v-else>
            <section class="table-scroll" role="region" tabindex="0" aria-label="在住记录列表，可横向滚动">
              <el-table :data="assignmentPage.list.value" row-key="id" stripe>
              <el-table-column label="学生" min-width="150">
                <template #default="{ row }">
                  {{ row.studentName ?? DASH }}（{{ row.studentNo ?? DASH }}）
                  <el-tag v-if="row.studentDeleted" type="info" size="small" effect="plain">已删除</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="clazzName" label="班级" min-width="120" />
              <el-table-column prop="bedLabel" label="床位" min-width="130" />
              <el-table-column label="入住时间" min-width="160">
                <template #default="{ row }">{{ formatDateTimeSecond(row.checkInAt) }}</template>
              </el-table-column>
              <el-table-column label="退宿/调出时间" min-width="160">
                <template #default="{ row }">{{ formatDateTimeSecond(row.checkOutAt) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <el-tag :type="tagType(row.status)" effect="plain">{{ labelOf(row) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="operatorName" label="操作人" width="110" />
              <el-table-column label="操作" width="150" fixed="right">
                <template #default="{ row }">
                  <el-button v-if="row.status === 1" link type="warning"
                    :aria-label="`为 ${row.studentName ?? ''} 办理退宿`" @click="checkout(row)">退宿</el-button>
                  <el-button link type="primary" :aria-label="`查看 ${row.studentName ?? ''} 的宿舍历史`"
                    @click="openHistory(row.studentId)">历史</el-button>
                </template>
              </el-table-column>
              </el-table>
            </section>
            <div class="pagination-bar">
              <el-pagination v-model:current-page="assignmentPage.query.page"
                v-model:page-size="assignmentPage.query.size" :total="assignmentPage.total.value"
                :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper" background
                aria-label="住宿记录分页" @current-change="assignmentPage.changePage"
                @size-change="assignmentPage.changeSize" />
            </div>
          </template>
        </AsyncBlock>
      </el-tab-pane>
    </el-tabs>

    <FormDialog v-model="assignVisible" title="分配宿舍" :design-width="520" :dirty="assignDirty"
      :saving="assignSaving" confirm-text="分配" @confirm="submitAssign" @closed="assignSubmitError = ''">
      <el-alert v-if="assignSubmitError" type="error" :closable="false" show-icon role="alert"
        aria-live="assertive" class="form-alert" :title="assignSubmitError" />
      <el-form ref="assignFormRef" v-form-a11y :model="assignForm" :rules="assignRules" label-width="90px">
        <el-form-item label="学生">
          <span>{{ assignStudent?.studentName }}（{{ assignStudent?.studentNo }}）{{ assignStudent?.clazzName ?? '' }}</span>
        </el-form-item>
        <el-form-item label="楼栋" prop="buildingId">
          <el-select v-model="assignForm.buildingId" placeholder="选择楼栋" filterable style="width: 100%"
            @change="onBuildingChange">
            <el-option v-for="item in buildingOptions" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="房间" prop="roomId">
          <el-select v-model="assignForm.roomId" placeholder="选择有空闲床位的房间" filterable
            :disabled="!assignForm.buildingId" style="width: 100%" @change="onRoomChange">
            <el-option v-for="item in roomOptions" :key="item.id"
              :label="`${item.label}（${item.extra ?? ''}）`" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="床位" prop="bedId">
          <el-select v-model="assignForm.bedId" placeholder="选择空闲床位" filterable
            :disabled="!assignForm.roomId" style="width: 100%">
            <el-option v-for="item in bedOptions" :key="item.id" :label="`${item.bedNo} 号床`" :value="item.id" />
          </el-select>
        </el-form-item>
      </el-form>
    </FormDialog>

    <el-drawer v-model="historyVisible" :size="isNarrow ? '100%' : '720px'"
      @opened="onHistoryOpened" @closed="onHistoryClosed">
      <template #header="{ titleId }">
        <h2 :id="titleId" ref="historyTitleRef" tabindex="-1" class="history-drawer-title">学生宿舍历史</h2>
      </template>
      <AsyncBlock :loading="historyLoading" :error="historyError" @retry="reloadHistory">
        <template v-if="history">
          <h3 class="history-title">
            {{ history.studentName }}（{{ history.studentNo }}）
            <el-tag v-if="history.studentDeleted" type="info" size="small" effect="plain">已删除</el-tag>
          </h3>
          <p class="history-sub">{{ history.clazzName ?? DASH }} · {{ history.genderLabel ?? DASH }} ·
            {{ history.studentStatusLabel ?? DASH }}</p>
          <h3>住宿记录</h3>
          <TableEmpty v-if="history.assignments.length === 0" empty-text="暂无住宿记录" />
          <section v-else class="table-scroll" role="region" tabindex="0" aria-label="学生住宿记录，可横向滚动">
            <el-table :data="history.assignments" size="small">
            <el-table-column prop="bedLabel" label="床位" min-width="120" />
            <el-table-column label="入住" min-width="150">
              <template #default="{ row }">{{ formatDateTimeSecond(row.checkInAt) }}</template>
            </el-table-column>
            <el-table-column label="退宿/调出" min-width="150">
              <template #default="{ row }">{{ formatDateTimeSecond(row.checkOutAt) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="80">
              <template #default="{ row }">{{ row.statusLabel ?? DASH }}</template>
            </el-table-column>
            </el-table>
          </section>
          <h3>调宿申请</h3>
          <TableEmpty v-if="history.transfers.length === 0" empty-text="暂无调宿申请" />
          <section v-else class="table-scroll" role="region" tabindex="0" aria-label="学生调宿申请，可横向滚动">
            <el-table :data="history.transfers" size="small">
            <el-table-column prop="fromBedLabel" label="原床位" min-width="110" />
            <el-table-column prop="toBedLabel" label="目标床位" min-width="110" />
            <el-table-column label="状态" width="80">
              <template #default="{ row }">{{ row.statusLabel ?? DASH }}</template>
            </el-table-column>
            <el-table-column label="申请时间" min-width="150">
              <template #default="{ row }">{{ formatDateTimeSecond(row.createdAt) }}</template>
            </el-table-column>
            </el-table>
          </section>
        </template>
      </AsyncBlock>
    </el-drawer>
  </div>
</template>

<style scoped>
.page-alert,
.form-alert {
  margin-bottom: 12px;
}

.history-drawer-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
}

.history-drawer-title:focus {
  outline: none;
}

.history-drawer-title:focus-visible {
  outline: 2px solid var(--sms-focus);
  outline-offset: 2px;
}

.history-title {
  margin: 0 0 4px;
  font-size: 16px;
}

.history-sub {
  margin: 0 0 16px;
  color: #6b7785;
  font-size: 13px;
}

h3 {
  margin: 16px 0 8px;
  font-size: 14px;
}
</style>
