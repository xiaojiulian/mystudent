<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { EChartsOption } from 'echarts'
import { attendanceStats, classAttendanceStats, pageAttendance } from '@/api/attendance'
import { courseOptions } from '@/api/course'
import { classOptions } from '@/api/clazz'
import { studentOptions } from '@/api/student'
import { useListPage } from '@/composables/useListPage'
import { errorMessage, formatCount, formatDate, formatRate, DASH } from '@/utils/format'
import { dictItem, type DictItem } from '@/utils/constants'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import ChartCard from '@/components/ChartCard.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { Attendance, AttendanceStats, ChartItem, OptionItem } from '@/types'

/** 考勤状态字典（后端 AttendanceTakeDTO.status）：1 出勤 / 2 迟到 / 3 请假 / 4 缺勤。 */
const ATTENDANCE_STATUS: DictItem[] = [
  { value: 1, label: '出勤', tagType: 'success' },
  { value: 2, label: '迟到', tagType: 'warning' },
  { value: 3, label: '请假', tagType: 'info' },
  { value: 4, label: '缺勤', tagType: 'danger' }
]

/** 记录检索条件（对齐 AttendanceQuery；start/end 用两个日期选择器，避免范围组件的取值歧义）。 */
interface AttendanceListQuery {
  page: number
  size: number
  courseId?: number
  clazzId?: number
  studentId?: number
  status?: number
  start?: string
  end?: string
}

const router = useRouter()

const courses = ref<OptionItem[]>([])
const clazzes = ref<OptionItem[]>([])
const students = ref<OptionItem[]>([])
const studentLoading = ref(false)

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
} = useListPage<Attendance, AttendanceListQuery>({
  createQuery: () => ({
    page: 1,
    size: 10,
    courseId: undefined,
    clazzId: undefined,
    studentId: undefined,
    status: undefined,
    start: '',
    end: ''
  }),
  fetcher: (q) =>
    pageAttendance({
      page: q.page,
      size: q.size,
      courseId: q.courseId,
      clazzId: q.clazzId,
      studentId: q.studentId,
      status: q.status,
      start: q.start || undefined,
      end: q.end || undefined
    })
})

/** 统计区：课程维度与班级维度各自独立加载、独立失败（FR-DASH-03）。 */
const courseStats = ref<AttendanceStats | null>(null)
const courseStatsLoading = ref(false)
const courseStatsError = ref('')
const classStats = ref<AttendanceStats | null>(null)
const classStatsLoading = ref(false)
const classStatsError = ref('')

const hasFilter = computed(() =>
  Boolean(
    query.courseId ||
      query.clazzId ||
      query.studentId ||
      query.status ||
      query.start ||
      query.end
  )
)

/** 指标卡：应到 / 出勤 / 迟到 / 请假 / 缺勤 / 出勤率（D-1 口径）。 */
function statCards(stats: AttendanceStats | null) {
  return [
    {
      label: '应到',
      value: stats ? formatCount(stats.total) : null,
      hint: '出勤 + 迟到 + 请假 + 缺勤（请假计入应到，D-1）',
      icon: 'UserFilled',
      color: '#2f6fed'
    },
    {
      label: '出勤',
      value: stats ? formatCount(stats.attend) : null,
      hint: '状态为「出勤」的记录人次',
      icon: 'CircleCheck',
      color: '#12b886'
    },
    {
      label: '迟到',
      value: stats ? formatCount(stats.late) : null,
      hint: '迟到计入出勤率分子（D-1）',
      icon: 'Clock',
      color: '#f59f00'
    },
    {
      label: '请假',
      value: stats ? formatCount(stats.leaveCount) : null,
      hint: '请假计入应到、不计为缺勤（D-1）',
      icon: 'DocumentChecked',
      color: '#0b7285'
    },
    {
      label: '缺勤',
      value: stats ? formatCount(stats.absent) : null,
      hint: '状态为「缺勤」的记录人次',
      icon: 'CircleClose',
      color: '#e03131'
    },
    {
      label: '出勤率',
      value: stats ? formatRate(stats.rate) : null,
      hint: '(出勤 + 迟到) / 应到；分母为 0 显示「—」',
      icon: 'PieChart',
      color: '#7048e8'
    }
  ]
}

const courseStatCards = computed(() => statCards(courseStats.value))
const classStatCards = computed(() => statCards(classStats.value))

const trendItems = computed<ChartItem[]>(() => courseStats.value?.trend ?? [])

const trendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 20, top: 30, bottom: 40 },
  xAxis: {
    type: 'category',
    data: trendItems.value.map((item) => item.name),
    axisLabel: { interval: 0 }
  },
  yAxis: { type: 'value', name: '人次', minInterval: 1 },
  series: [
    {
      type: 'line',
      smooth: true,
      symbolSize: 8,
      data: trendItems.value.map((item) => item.value),
      areaStyle: { opacity: 0.15 },
      lineStyle: { width: 3 },
      itemStyle: { color: '#2f6fed' }
    }
  ]
}))

const trendSummary = computed(() =>
  trendItems.value.length
    ? `考勤趋势折线图（每日出勤 + 迟到人次）：${trendItems.value
        .map((item) => `${item.name} ${item.value} 人次`)
        .join('，')}`
    : '考勤趋势折线图，暂无数据'
)

async function loadRefs(): Promise<void> {
  try {
    const [courseList, clazzList] = await Promise.all([courseOptions(), classOptions()])
    courses.value = courseList
    clazzes.value = clazzList
  } catch {
    // 选项加载失败不阻断主流程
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

async function loadCourseStats(): Promise<void> {
  const courseId = query.courseId
  if (!courseId) {
    courseStats.value = null
    courseStatsError.value = ''
    return
  }
  courseStatsLoading.value = true
  courseStatsError.value = ''
  try {
    courseStats.value = await attendanceStats({
      courseId,
      clazzId: query.clazzId,
      start: query.start || undefined,
      end: query.end || undefined
    })
  } catch (err) {
    courseStatsError.value = errorMessage(err, '课程考勤统计加载失败，请重试')
    courseStats.value = null
  } finally {
    courseStatsLoading.value = false
  }
}

async function loadClassStats(): Promise<void> {
  const clazzId = query.clazzId
  if (!clazzId) {
    classStats.value = null
    classStatsError.value = ''
    return
  }
  classStatsLoading.value = true
  classStatsError.value = ''
  try {
    classStats.value = await classAttendanceStats({
      clazzId,
      courseId: query.courseId,
      start: query.start || undefined,
      end: query.end || undefined
    })
  } catch (err) {
    classStatsError.value = errorMessage(err, '班级考勤统计加载失败，请重试')
    classStats.value = null
  } finally {
    classStatsLoading.value = false
  }
}

function refresh(): void {
  void search()
  void loadCourseStats()
  void loadClassStats()
}

function resetAll(): void {
  void reset()
  void loadCourseStats()
  void loadClassStats()
}

function attendanceLabel(status: number, statusLabel?: string): string {
  return statusLabel ?? dictItem(ATTENDANCE_STATUS, status)?.label ?? DASH
}

function attendanceTagType(status: number): DictItem['tagType'] {
  return dictItem(ATTENDANCE_STATUS, status)?.tagType ?? 'info'
}

onMounted(async () => {
  await Promise.all([load(), loadRefs(), onStudentSearch('')])
})
</script>

<template>
  <div>
    <div class="page-card">
      <PageHeader title="考勤管理" description="检索考勤记录，按课程 / 班级维度汇总应到、出勤、迟到、请假、缺勤与出勤率。">
        <template #actions>
          <el-button type="primary" :icon="'EditPen'" @click="router.push('/attendance/take')">去点名</el-button>
          <el-button :icon="'Refresh'" :loading="loading" @click="refresh">刷新</el-button>
        </template>
      </PageHeader>

      <div class="page-toolbar" role="search">
        <el-select
          v-model="query.courseId"
          class="toolbar-field-sm"
          placeholder="全部课程"
          clearable
          filterable
          aria-label="按课程筛选"
          @change="refresh"
        >
          <el-option v-for="item in courses" :key="item.id" :label="item.label" :value="item.id" />
        </el-select>
        <el-select
          v-model="query.clazzId"
          class="toolbar-field-sm"
          placeholder="全部班级"
          clearable
          filterable
          aria-label="按班级筛选"
          @change="refresh"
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
          @change="refresh"
        >
          <el-option v-for="item in students" :key="item.id" :label="item.label" :value="item.id" />
        </el-select>
        <el-select
          v-model="query.status"
          class="toolbar-field-sm"
          placeholder="全部状态"
          clearable
          aria-label="按考勤状态筛选"
          @change="refresh"
        >
          <el-option v-for="item in ATTENDANCE_STATUS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-date-picker
          v-model="query.start"
          class="toolbar-field-sm"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="开始日期"
          aria-label="考勤开始日期"
          @change="refresh"
        />
        <el-date-picker
          v-model="query.end"
          class="toolbar-field-sm"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="结束日期"
          aria-label="考勤结束日期"
          @change="refresh"
        />
        <el-button type="primary" :icon="'Search'" @click="refresh">查询</el-button>
        <el-button :icon="'Refresh'" @click="resetAll">重置</el-button>
      </div>
    </div>

    <AsyncBlock :loading="courseStatsLoading" :error="courseStatsError" min-height="120px" @retry="loadCourseStats">
      <div class="section-head">
        <h2 class="section-title">课程维度统计</h2>
        <el-popover placement="bottom-end" :width="340" trigger="click">
          <template #reference>
            <el-button link type="primary" :icon="'QuestionFilled'">口径说明（D-1）</el-button>
          </template>
          <div class="caliber-help">
            <p class="caliber-help-title">考勤口径（design.md §10.5 / D-1）</p>
            <ul>
              <li>应到 = 出勤 + 迟到 + 请假 + 缺勤</li>
              <li>出勤率 = (出勤 + 迟到) / 应到</li>
              <li>请假计入应到，不计为缺勤；迟到计入出勤</li>
              <li>分母为 0 显示「—」，不显示 0%</li>
            </ul>
          </div>
        </el-popover>
      </div>
      <p v-if="!query.courseId" class="stats-hint">选择课程后展示该课程维度的考勤统计。</p>
      <div v-else class="stat-grid">
        <StatCard
          v-for="card in courseStatCards"
          :key="card.label"
          :label="card.label"
          :value="card.value"
          :hint="card.hint"
          :icon="card.icon"
          :color="card.color"
        />
      </div>
    </AsyncBlock>

    <AsyncBlock :loading="classStatsLoading" :error="classStatsError" min-height="120px" @retry="loadClassStats">
      <h2 class="section-title">班级维度统计</h2>
      <p v-if="!query.clazzId" class="stats-hint">选择班级后展示该班级维度的考勤统计。</p>
      <div v-else class="stat-grid">
        <StatCard
          v-for="card in classStatCards"
          :key="card.label"
          :label="card.label"
          :value="card.value"
          :hint="card.hint"
          :icon="card.icon"
          :color="card.color"
        />
      </div>
    </AsyncBlock>

    <ChartCard
      title="考勤趋势（出勤 + 迟到）"
      :summary="trendSummary"
      :option="trendOption"
      :items="trendItems"
      :loading="courseStatsLoading"
      :error="courseStatsError"
      name-column="日期"
      value-column="出勤+迟到（人次）"
      @retry="loadCourseStats"
    />

    <div class="page-card records-card">
      <h2 class="section-title">考勤记录</h2>
      <AsyncBlock :error="error" @retry="load">
        <section class="table-scroll" role="region" aria-label="考勤记录列表">
          <el-table v-loading="loading" :data="list" border stripe>
            <el-table-column prop="studentNo" label="学号" width="140">
              <template #default="{ row }">
                <span class="mono">{{ row.studentNo ?? DASH }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="studentName" label="姓名" width="110">
              <template #default="{ row }">{{ row.studentName ?? DASH }}</template>
            </el-table-column>
            <el-table-column prop="courseName" label="课程" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.courseName ?? DASH }}</template>
            </el-table-column>
            <el-table-column label="日期" width="130">
              <template #default="{ row }">
                <span class="mono">{{ formatDate(row.attendanceDate) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="110" align="center">
              <template #default="{ row }">
                <el-tag :type="attendanceTagType(row.status)" size="small" effect="plain">
                  {{ attendanceLabel(row.status, row.statusLabel) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.remark || DASH }}</template>
            </el-table-column>
            <template #empty>
              <TableEmpty
                :loading="loading"
                :filtered="hasFilter"
                empty-text="暂无考勤记录"
                filtered-text="没有符合条件的考勤记录"
                @clear="resetAll"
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
          aria-label="考勤记录分页"
          @current-change="changePage"
          @size-change="changeSize"
        />
      </div>
    </div>
  </div>
</template>

<style scoped>
.section-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.section-title {
  margin: 0 0 12px;
  font-size: 15px;
  font-weight: 600;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 14px;
  margin-bottom: 14px;
}

.stats-hint {
  margin: 0 0 14px;
  color: var(--sms-muted);
  font-size: 13px;
}

.records-card {
  margin-top: 14px;
}

.caliber-help-title {
  margin: 0 0 8px;
  font-weight: 600;
}

.caliber-help ul {
  margin: 0;
  padding-left: 18px;
}

.caliber-help li {
  margin-bottom: 4px;
}
</style>
