<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listCourseEnrollments, courseOptions } from '@/api/course'
import { takeAttendance } from '@/api/attendance'
import { confirmAction } from '@/composables/useConfirm'
import { errorMessage, formatCount, formatDate, DASH } from '@/utils/format'
import type { DictItem } from '@/utils/constants'
import PageHeader from '@/components/PageHeader.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { AttendanceTakeItem, OptionItem } from '@/types'

/**
 * 考勤状态字典（后端 AttendanceTakeDTO.status）：
 * 1 出勤 / 2 迟到 / 3 请假 / 4 缺勤。文字 + 颜色双通道（BR-11），本页本地映射。
 */
const ATTENDANCE_STATUS: DictItem[] = [
  { value: 1, label: '出勤', tagType: 'success' },
  { value: 2, label: '迟到', tagType: 'warning' },
  { value: 3, label: '请假', tagType: 'info' },
  { value: 4, label: '缺勤', tagType: 'danger' }
]

interface TakeRow {
  studentId: number
  studentNo: string
  studentName: string
  clazzName: string
  /** 1 出勤 / 2 迟到 / 3 请假 / 4 缺勤；null 表示未标记。 */
  status: number | null
  remark: string
}

const router = useRouter()

function todayString(): string {
  const now = new Date()
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

const courses = ref<OptionItem[]>([])
const coursesLoading = ref(false)

const form = reactive<{ courseId?: number; attendanceDate: string }>({
  courseId: undefined,
  attendanceDate: todayString()
})

const rows = ref<TakeRow[]>([])
const rosterLoading = ref(false)
const rosterError = ref('')
const submitting = ref(false)

const courseLabel = computed(
  () => courses.value.find((item) => item.id === form.courseId)?.label ?? DASH
)

/** 各状态人数（提交前汇总确认用，FR-ATT-03）。 */
const counts = computed<Record<number, number>>(() => {
  const result: Record<number, number> = { 1: 0, 2: 0, 3: 0, 4: 0 }
  rows.value.forEach((row) => {
    if (row.status !== null) {
      result[row.status] = (result[row.status] ?? 0) + 1
    }
  })
  return result
})

const unmarkedCount = computed(() => rows.value.filter((row) => row.status === null).length)

const summaryText = computed(() =>
  ATTENDANCE_STATUS.map((item) => `${item.label} ${formatCount(counts.value[item.value] ?? 0)} 人`).join('，')
)

/** 日期可选范围：最近 30 天内，且不得晚于今天（§7.7.1）。 */
function disabledDate(date: Date): boolean {
  const today = new Date()
  today.setHours(23, 59, 59, 999)
  const earliest = new Date()
  earliest.setHours(0, 0, 0, 0)
  earliest.setDate(earliest.getDate() - 30)
  return date.getTime() > today.getTime() || date.getTime() < earliest.getTime()
}

async function loadCourses(): Promise<void> {
  coursesLoading.value = true
  try {
    courses.value = await courseOptions()
  } catch {
    courses.value = []
  } finally {
    coursesLoading.value = false
  }
}

/** 名单来源：课程选课名单中状态=已选的学生，按学号排序（§7.7.1）。 */
async function loadRoster(): Promise<void> {
  const courseId = form.courseId
  if (!courseId) {
    rows.value = []
    rosterError.value = ''
    return
  }
  rosterLoading.value = true
  rosterError.value = ''
  try {
    const list = await listCourseEnrollments(courseId)
    rows.value = list
      .filter((item) => item.status === 1)
      .map((item): TakeRow => ({
        studentId: item.studentId,
        studentNo: item.studentNo ?? DASH,
        studentName: item.studentName ?? DASH,
        clazzName: item.clazzName ?? DASH,
        // 默认「出勤」；如需重新标记可用「全部清空标记」后再逐行标记。
        status: 1,
        remark: ''
      }))
      .sort((a, b) => a.studentNo.localeCompare(b.studentNo, 'zh-CN'))
  } catch (err) {
    rosterError.value = errorMessage(err, '点名名单加载失败，请重试')
    rows.value = []
  } finally {
    rosterLoading.value = false
  }
}

function markAllPresent(): void {
  rows.value.forEach((row) => {
    row.status = 1
  })
}

function clearMarks(): void {
  rows.value.forEach((row) => {
    row.status = null
  })
}

async function handleSubmit(): Promise<void> {
  if (submitting.value) {
    return
  }
  const courseId = form.courseId
  const attendanceDate = form.attendanceDate
  if (!courseId) {
    ElMessage.warning('请先选择课程')
    return
  }
  if (!attendanceDate) {
    ElMessage.warning('请选择考勤日期')
    return
  }
  if (!rows.value.length) {
    ElMessage.warning('当前课程暂无可点名学生（仅统计已选学生）')
    return
  }
  if (unmarkedCount.value > 0) {
    ElMessage.warning(`还有 ${unmarkedCount.value} 名学生未标记状态，请标记后再提交`)
    return
  }
  const ok = await confirmAction(
    `课程「${courseLabel.value}」${formatDate(attendanceDate)} 点名汇总：${summaryText.value}。确认提交？`,
    { title: '提交点名', confirmText: '提交点名', type: 'info' }
  )
  if (!ok) {
    return
  }
  submitting.value = true
  try {
    const records: AttendanceTakeItem[] = rows.value.map((row) => ({
      studentId: row.studentId,
      // 已在上方校验未标记人数为 0，此处兜底默认「出勤」。
      status: row.status ?? 1,
      remark: row.remark.trim() || undefined
    }))
    await takeAttendance({ courseId, attendanceDate, records })
    ElMessage.success('点名已提交')
    await loadRoster()
  } catch (err) {
    ElMessage.error(errorMessage(err, '点名提交失败，请重试'))
  } finally {
    submitting.value = false
  }
}

watch(
  () => form.courseId,
  () => {
    void loadRoster()
  }
)

onMounted(loadCourses)
</script>

<template>
  <div class="page-card">
    <PageHeader title="考勤点名" description="选择课程与日期，为在册（已选）学生标记出勤状态后提交。">
      <template #actions>
        <el-button :icon="'Back'" @click="router.push('/attendance')">返回考勤管理</el-button>
      </template>
    </PageHeader>

    <div class="page-toolbar" role="search">
      <el-select
        v-model="form.courseId"
        class="toolbar-field"
        placeholder="请选择课程"
        clearable
        filterable
        :loading="coursesLoading"
        aria-label="选择课程"
      >
        <el-option v-for="item in courses" :key="item.id" :label="item.label" :value="item.id" />
      </el-select>
      <el-date-picker
        v-model="form.attendanceDate"
        class="toolbar-field-sm"
        type="date"
        value-format="YYYY-MM-DD"
        placeholder="选择日期"
        :disabled-date="disabledDate"
        aria-label="选择考勤日期"
      />
      <el-button :icon="'Refresh'" :loading="rosterLoading" :disabled="!form.courseId" @click="loadRoster">
        重新加载名单
      </el-button>
    </div>

    <p class="take-hint">
      教师仅可对本人的所授课程点名（由服务端校验）；日期可选最近 30 天内且不得晚于今天。
    </p>

    <AsyncBlock :error="rosterError" @retry="loadRoster">
      <div class="roster-bar">
        <span v-for="item in ATTENDANCE_STATUS" :key="item.value" class="roster-count">
          <el-tag :type="item.tagType" size="small" effect="plain">{{ item.label }}</el-tag>
          <span class="mono">{{ formatCount(counts[item.value] ?? 0) }}</span>
        </span>
        <span class="roster-count unmarked" role="status" aria-live="polite">
          未标记 <span class="mono">{{ formatCount(unmarkedCount) }}</span> 人 / 共
          <span class="mono">{{ formatCount(rows.length) }}</span> 人
        </span>
      </div>

      <section class="table-scroll" role="region" aria-label="点名名单">
        <el-table v-loading="rosterLoading" :data="rows" border stripe>
          <el-table-column prop="studentNo" label="学号" width="140">
            <template #default="{ row }">
              <span class="mono">{{ row.studentNo }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="studentName" label="姓名" width="110" />
          <el-table-column prop="clazzName" label="班级" min-width="140">
            <template #default="{ row }">{{ row.clazzName }}</template>
          </el-table-column>
          <el-table-column label="状态" min-width="300">
            <template #default="{ row }">
              <el-radio-group v-model="row.status" :aria-label="`${row.studentName} 的考勤状态`">
                <el-radio v-for="item in ATTENDANCE_STATUS" :key="item.value" :value="item.value">
                  {{ item.label }}
                </el-radio>
              </el-radio-group>
            </template>
          </el-table-column>
          <el-table-column label="备注" min-width="180">
            <template #default="{ row }">
              <el-input v-model="row.remark" placeholder="可选" :aria-label="`${row.studentName} 的备注`" />
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="rosterLoading"
              :filtered="Boolean(form.courseId)"
              empty-text="请选择课程以加载点名名单"
              filtered-text="该课程暂无已选学生"
            />
          </template>
        </el-table>
      </section>

      <div class="submit-bar">
        <el-button :disabled="!rows.length" @click="markAllPresent">全部标记为出勤</el-button>
        <el-button :disabled="!rows.length" @click="clearMarks">全部清空标记</el-button>
        <span class="spacer"></span>
        <el-button
          type="primary"
          :loading="submitting"
          :disabled="!rows.length"
          @click="handleSubmit"
        >
          提交点名
        </el-button>
      </div>

      <p class="take-hint">
        同一课程同一天重复提交将更新已有记录（同课程同学生同一天仅一条），不会产生重复数据；如需修改可重新加载名单后再次提交。
      </p>
    </AsyncBlock>
  </div>
</template>

<style scoped>
.take-hint {
  margin: 0 0 12px;
  color: var(--sms-muted);
  font-size: 12px;
}

.roster-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
  margin-bottom: 12px;
}

.roster-count {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
}

.roster-count.unmarked {
  color: var(--sms-muted);
}

.submit-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 16px;
}

.submit-bar .spacer {
  flex: 1 1 auto;
}
</style>
