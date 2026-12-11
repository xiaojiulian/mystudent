<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import {
  getClassDistribution,
  getCourseTypeDistribution,
  getEnrollmentTrend,
  getOverview,
  getScoreDistribution
} from '@/api/dashboard'
import { useUserStore } from '@/store/user'
import { roleLabel } from '@/config/roles'
import { errorMessage, formatAverage, formatCount, formatRate } from '@/utils/format'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import ChartCard from '@/components/ChartCard.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import type { ChartItem, DashboardOverview } from '@/types'

const userStore = useUserStore()

/** 每个区块独立加载/独立失败（FR-DASH-03），一个失败不影响其他区块。 */
interface BlockState<T> {
  data: T
  loading: boolean
  error: string
}

function createBlock<T>(fetcher: () => Promise<T>, initial: T) {
  const state = reactive({ data: initial, loading: false, error: '' }) as BlockState<T>
  async function run(): Promise<void> {
    state.loading = true
    state.error = ''
    try {
      state.data = await fetcher()
    } catch (err) {
      state.error = errorMessage(err, '加载失败，请重试')
    } finally {
      state.loading = false
    }
  }
  return { state, run }
}

const overview = createBlock<DashboardOverview | null>(getOverview, null)
const scoreDist = createBlock<ChartItem[]>(getScoreDistribution, [])
const classDist = createBlock<ChartItem[]>(getClassDistribution, [])
const enrollment = createBlock<ChartItem[]>(getEnrollmentTrend, [])
const courseType = createBlock<ChartItem[]>(getCourseTypeDistribution, [])

const refreshing = ref(false)

/**
 * 统计范围说明（FR-DASH-02 / AC-1 / AC-5）。
 *
 * 后端 `DashboardService.overview()` 已按角色返回不同范围与字段集合，并带 `scope` 标识
 * （SCHOOL / TEACHER / STUDENT）。前端据此如实标注，不硬编码「全校」。
 */
const SCOPE_LABEL: Record<string, string> = {
  SCHOOL: '全校',
  TEACHER: '所授课程与班主任班级',
  STUDENT: '本人'
}

const scopeText = computed(() => {
  const fallback = userStore.isAdmin ? 'SCHOOL' : userStore.isTeacher ? 'TEACHER' : 'STUDENT'
  const scope = overview.state.data?.scope || fallback
  return `统计范围：${SCOPE_LABEL[scope] ?? SCOPE_LABEL.SCHOOL}`
})

const roleText = computed(() => roleLabel(userStore.role))

const statCards = computed(() => {
  const data = overview.state.data
  const cards: { label: string; value: string | null; hint: string; icon: string; color: string }[] = []

  if (userStore.isAdmin) {
    cards.push(
      { label: '学生总数', value: data ? formatCount(data.studentCount) : null, hint: '未停用的学生数量', icon: 'User', color: '#2f6fed' },
      { label: '教师总数', value: data ? formatCount(data.teacherCount) : null, hint: '教师数量', icon: 'Avatar', color: '#12b886' },
      { label: '班级总数', value: data ? formatCount(data.clazzCount) : null, hint: '未停用的班级数量', icon: 'School', color: '#f59f00' },
      { label: '课程总数', value: data ? formatCount(data.courseCount) : null, hint: '未停用的课程数量', icon: 'Reading', color: '#7048e8' }
    )
  } else if (userStore.isTeacher) {
    cards.push(
      { label: '我的学生', value: data ? formatCount(data.studentCount) : null, hint: '本人班主任班级的未停用学生数', icon: 'User', color: '#2f6fed' },
      { label: '我的课程', value: data ? formatCount(data.courseCount) : null, hint: '本人所授课程数', icon: 'Reading', color: '#7048e8' },
      { label: '我的班级', value: data ? formatCount(data.clazzCount) : null, hint: '本人担任班主任的班级数', icon: 'School', color: '#f59f00' }
    )
  } else {
    cards.push({
      label: '已选课程',
      value: data ? formatCount(data.courseCount) : null,
      hint: '本人已选且未退的课程数',
      icon: 'Tickets',
      color: '#7048e8'
    })
  }

  cards.push(
    { label: '成绩记录', value: data ? formatCount(data.scoreCount) : null, hint: '范围内已录入的成绩条数', icon: 'Medal', color: '#e8590c' },
    { label: '平均分', value: data ? formatAverage(data.averageScore) : null, hint: '范围内成绩的平均分（保留 2 位小数）', icon: 'TrendCharts', color: '#0b7285' },
    { label: '及格率', value: data ? formatRate(data.passRate) : null, hint: '成绩 ≥60 记录占比', icon: 'PieChart', color: '#c2255c' },
    { label: '今日出勤率', value: data ? formatRate(data.todayAttendanceRate) : null, hint: '今日出勤率（D-1 口径）；无考勤记录显示「—」', icon: 'Calendar', color: '#12b886' }
  )

  return cards
})

const palette = ['#2f6fed', '#12b886', '#f59f00', '#7048e8', '#e8590c', '#0b7285', '#c2255c']

const scoreOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 20, top: 30, bottom: 30 },
  xAxis: { type: 'category', data: scoreDist.state.data.map((item) => item.name) },
  yAxis: { type: 'value', name: '人次' },
  series: [
    {
      type: 'bar',
      data: scoreDist.state.data.map((item) => item.value),
      barMaxWidth: 44,
      itemStyle: {
        borderRadius: [6, 6, 0, 0],
        color: (params: { dataIndex: number }) => palette[params.dataIndex % palette.length]
      }
    }
  ]
}))

const classOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 20, top: 30, bottom: 60 },
  xAxis: {
    type: 'category',
    data: classDist.state.data.map((item) => item.name),
    axisLabel: { rotate: 30, interval: 0 }
  },
  yAxis: { type: 'value', name: '人数' },
  series: [
    {
      type: 'bar',
      data: classDist.state.data.map((item) => item.value),
      barMaxWidth: 36,
      itemStyle: { borderRadius: [6, 6, 0, 0], color: '#2f6fed' }
    }
  ]
}))

const enrollmentOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 20, top: 30, bottom: 30 },
  xAxis: { type: 'category', data: enrollment.state.data.map((item) => item.name) },
  yAxis: { type: 'value', name: '人数' },
  series: [
    {
      type: 'line',
      smooth: true,
      symbolSize: 8,
      data: enrollment.state.data.map((item) => item.value),
      areaStyle: { opacity: 0.15 },
      lineStyle: { width: 3 },
      itemStyle: { color: '#12b886' }
    }
  ]
}))

const courseTypeOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'item' },
  legend: { bottom: 0 },
  series: [
    {
      type: 'pie',
      radius: ['45%', '70%'],
      avoidLabelOverlap: true,
      label: { formatter: '{b}: {c} ({d}%)' },
      data: courseType.state.data.map((item, index) => ({
        name: item.name,
        value: item.value,
        itemStyle: { color: palette[index % palette.length] }
      }))
    }
  ]
}))

async function refreshAll(): Promise<void> {
  refreshing.value = true
  try {
    await Promise.all([
      overview.run(),
      scoreDist.run(),
      classDist.run(),
      enrollment.run(),
      courseType.run()
    ])
  } finally {
    refreshing.value = false
  }
}

onMounted(refreshAll)
</script>

<template>
  <div>
    <PageHeader title="数据看板" :description="`${roleText}视角 · ${scopeText}`">
      <template #actions>
        <el-button :icon="'Refresh'" :loading="refreshing" @click="refreshAll">刷新</el-button>
      </template>
    </PageHeader>

    <!-- 指标卡区块：独立加载/独立失败 -->
    <AsyncBlock :error="overview.state.error" @retry="overview.run">
      <div v-if="overview.state.loading" class="stat-grid" role="status" aria-live="polite">
        <div v-for="n in 8" :key="n" class="page-card stat-skeleton">
          <el-skeleton :rows="2" animated />
        </div>
        <span class="visually-hidden">指标加载中</span>
      </div>
      <div v-else class="stat-grid">
        <StatCard
          v-for="card in statCards"
          :key="card.label"
          :label="card.label"
          :value="card.value"
          :hint="card.hint"
          :icon="card.icon"
          :color="card.color"
        />
      </div>
    </AsyncBlock>

    <div class="chart-grid">
      <ChartCard
        title="成绩分段分布"
        summary="成绩分段分布柱状图"
        :option="scoreOption"
        :items="scoreDist.state.data"
        :loading="scoreDist.state.loading"
        :error="scoreDist.state.error"
        name-column="分数段"
        value-column="人次"
        @retry="scoreDist.run"
      />
      <ChartCard
        title="班级人数分布"
        summary="班级人数分布柱状图"
        :option="classOption"
        :items="classDist.state.data"
        :loading="classDist.state.loading"
        :error="classDist.state.error"
        name-column="班级"
        value-column="人数"
        @retry="classDist.run"
      />
      <ChartCard
        title="入学年份趋势"
        summary="入学年份趋势折线图"
        :option="enrollmentOption"
        :items="enrollment.state.data"
        :loading="enrollment.state.loading"
        :error="enrollment.state.error"
        name-column="入学年份"
        value-column="人数"
        @retry="enrollment.run"
      />
      <ChartCard
        title="课程类型占比"
        summary="课程类型占比饼图"
        :option="courseTypeOption"
        :items="courseType.state.data"
        :loading="courseType.state.loading"
        :error="courseType.state.error"
        name-column="课程类型"
        value-column="课程数"
        @retry="courseType.run"
      />
    </div>
  </div>
</template>

<style scoped>
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 14px;
}

.stat-skeleton {
  padding: 16px;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.visually-hidden {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

/* 断点：xl/lg 4 列 → md 3 列 → sm 2 列（FR-RSP-07）。 */
@media (max-width: 1599px) {
  .stat-grid {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }
}

@media (max-width: 1199px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .chart-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 1023px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
