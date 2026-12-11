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
 * 统计范围说明（P1-1 / AC-1 / AC-5）。
 *
 * 事实：后端 `DashboardService.overview()` 及各分布端点当前均为**全校口径**
 * （`selectCount(null)`，无角色/refId 过滤），尚未按角色收敛。
 * 因此**不得**对学生/教师断言「本人 / 所授课程」——那与返回的数据不符，
 * 会误导用户并造成越权数据范围的口径错误。此处统一如实标注为全校口径，
 * 待后端支持按角色范围统计后再改为角色化文案（FR-DASH-01/02 的按角色指标列入未实现项）。
 */
const scopeText = '统计范围：全校（当前后端统一为全校口径，按角色的范围统计待后端支持）'

const roleText = computed(() => roleLabel(userStore.role))

const statCards = computed(() => {
  const data = overview.state.data
  return [
    {
      label: '学生总数',
      value: data ? formatCount(data.studentCount) : null,
      hint: '未停用的学生数量（当前含毕业）',
      icon: 'User',
      color: '#2f6fed'
    },
    {
      label: '教师总数',
      value: data ? formatCount(data.teacherCount) : null,
      hint: '在职教师数量',
      icon: 'Avatar',
      color: '#12b886'
    },
    {
      label: '班级总数',
      value: data ? formatCount(data.clazzCount) : null,
      hint: '未停用的班级数量',
      icon: 'School',
      color: '#f59f00'
    },
    {
      label: '课程总数',
      value: data ? formatCount(data.courseCount) : null,
      hint: '未停用的课程数量',
      icon: 'Reading',
      color: '#7048e8'
    },
    {
      label: '成绩记录',
      value: data ? formatCount(data.scoreCount) : null,
      hint: '已录入的成绩条数',
      icon: 'Medal',
      color: '#e8590c'
    },
    {
      label: '平均分',
      value: data ? formatAverage(data.averageScore) : null,
      hint: '全部成绩的平均分（保留 2 位小数）',
      icon: 'TrendCharts',
      color: '#0b7285'
    },
    {
      label: '及格率',
      value: data ? formatRate(data.passRate) : null,
      hint: '成绩 ≥60 记录占比',
      icon: 'PieChart',
      color: '#c2255c'
    }
  ]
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
        <div v-for="n in 7" :key="n" class="page-card stat-skeleton">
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
