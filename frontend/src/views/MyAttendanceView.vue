<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import { pageAttendance, studentAttendanceStats } from '@/api/attendance'
import { useListPage } from '@/composables/useListPage'
import { errorMessage, formatCount, formatDate, formatRate, DASH } from '@/utils/format'
import { dictItem, type DictItem } from '@/utils/constants'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import ChartCard from '@/components/ChartCard.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { Attendance, AttendanceQuery, AttendanceStats, ChartItem } from '@/types'

/** 考勤状态字典（后端 AttendanceTakeDTO.status）：1 出勤 / 2 迟到 / 3 请假 / 4 缺勤。 */
const ATTENDANCE_STATUS: DictItem[] = [
  { value: 1, label: '出勤', tagType: 'success' },
  { value: 2, label: '迟到', tagType: 'warning' },
  { value: 3, label: '请假', tagType: 'info' },
  { value: 4, label: '缺勤', tagType: 'danger' }
]

const stats = ref<AttendanceStats | null>(null)
const statsLoading = ref(false)
const statsError = ref('')

/**
 * 明细：后端按登录角色限定范围（学生仅返回本人记录，BR-9），
 * 前端只做分页与可选的日期范围筛选。
 */
const { query, list, total, loading, error, load, search, reset, changePage, changeSize } =
  useListPage<Attendance, AttendanceQuery>({
    createQuery: () => ({ page: 1, size: 10, start: '', end: '' }),
    fetcher: (q) =>
      pageAttendance({
        page: q.page,
        size: q.size,
        start: q.start || undefined,
        end: q.end || undefined
      })
  })

const hasFilter = computed(() => Boolean(query.start || query.end))

const summaryCards = computed(() => {
  const data = stats.value
  return [
    {
      label: '出勤',
      value: data ? formatCount(data.attend) : null,
      hint: '状态为「出勤」的记录人次',
      icon: 'CircleCheck',
      color: '#12b886'
    },
    {
      label: '迟到',
      value: data ? formatCount(data.late) : null,
      hint: '迟到计入出勤率分子（D-1）',
      icon: 'Clock',
      color: '#f59f00'
    },
    {
      label: '请假',
      value: data ? formatCount(data.leaveCount) : null,
      hint: '请假计入应到、不计为缺勤（D-1）',
      icon: 'DocumentChecked',
      color: '#0b7285'
    },
    {
      label: '缺勤',
      value: data ? formatCount(data.absent) : null,
      hint: '状态为「缺勤」的记录人次',
      icon: 'CircleClose',
      color: '#e03131'
    },
    {
      label: '出勤率',
      value: data ? formatRate(data.rate) : null,
      hint: '(出勤 + 迟到) / 应到；分母为 0 显示「—」',
      icon: 'PieChart',
      color: '#7048e8'
    }
  ]
})

const trendItems = computed<ChartItem[]>(() => stats.value?.trend ?? [])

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
    ? `我的考勤趋势折线图（每日出勤 + 迟到人次）：${trendItems.value
        .map((item) => `${item.name} ${item.value} 人次`)
        .join('，')}`
    : '我的考勤趋势折线图，暂无数据'
)

async function loadStats(): Promise<void> {
  statsLoading.value = true
  statsError.value = ''
  try {
    stats.value = await studentAttendanceStats({
      start: query.start || undefined,
      end: query.end || undefined
    })
  } catch (err) {
    statsError.value = errorMessage(err, '考勤统计加载失败，请重试')
    stats.value = null
  } finally {
    statsLoading.value = false
  }
}

function refresh(): void {
  void search()
  void loadStats()
}

function resetAll(): void {
  void reset()
  void loadStats()
}

function attendanceLabel(status: number, statusLabel?: string): string {
  return statusLabel ?? dictItem(ATTENDANCE_STATUS, status)?.label ?? DASH
}

function attendanceTagType(status: number): DictItem['tagType'] {
  return dictItem(ATTENDANCE_STATUS, status)?.tagType ?? 'info'
}

onMounted(async () => {
  await Promise.all([load(), loadStats()])
})
</script>

<template>
  <div>
    <div class="page-card">
      <PageHeader title="我的考勤" description="查看本人在各课程的出勤、迟到、请假、缺勤与出勤率，以及考勤明细。">
        <template #actions>
          <el-button :icon="'Refresh'" :loading="loading || statsLoading" @click="refresh">刷新</el-button>
        </template>
      </PageHeader>

      <div class="page-toolbar" role="search">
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
        <span class="spacer"></span>
        <el-popover placement="bottom-end" :width="340" trigger="click">
          <template #reference>
            <el-button link type="primary" :icon="'QuestionFilled'">出勤率口径说明（D-1）</el-button>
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
    </div>

    <AsyncBlock :loading="statsLoading" :error="statsError" min-height="160px" @retry="loadStats">
      <h2 class="section-title">考勤汇总</h2>
      <div class="stat-grid">
        <StatCard
          v-for="card in summaryCards"
          :key="card.label"
          :label="card.label"
          :value="card.value"
          :hint="card.hint"
          :icon="card.icon"
          :color="card.color"
        />
      </div>

      <ChartCard
        title="考勤趋势（出勤 + 迟到）"
        :summary="trendSummary"
        :option="trendOption"
        :items="trendItems"
        name-column="日期"
        value-column="出勤+迟到（人次）"
      />
    </AsyncBlock>

    <div class="page-card detail-card">
      <h2 class="section-title">考勤明细</h2>
      <AsyncBlock :error="error" @retry="load">
        <section class="table-scroll" role="region" aria-label="我的考勤明细">
          <el-table v-loading="loading" :data="list" border stripe>
            <el-table-column prop="courseName" label="课程" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ row.courseName ?? DASH }}</template>
            </el-table-column>
            <el-table-column label="日期" width="140">
              <template #default="{ row }">
                <span class="mono">{{ formatDate(row.attendanceDate) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="120" align="center">
              <template #default="{ row }">
                <el-tag :type="attendanceTagType(row.status)" size="small" effect="plain">
                  {{ attendanceLabel(row.status, row.statusLabel) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip>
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
          aria-label="我的考勤明细分页"
          @current-change="changePage"
          @size-change="changeSize"
        />
      </div>
    </div>
  </div>
</template>

<style scoped>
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

.detail-card {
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
