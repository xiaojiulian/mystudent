<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/BaseChart.vue'
import {
  getClassDistribution,
  getCourseTypeDistribution,
  getEnrollmentTrend,
  getOverview,
  getScoreDistribution
} from '@/api/dashboard'
import type { ChartItem, DashboardOverview } from '@/types'

const loading = ref(true)
const overview = ref<DashboardOverview | null>(null)
const scoreDist = ref<ChartItem[]>([])
const classDist = ref<ChartItem[]>([])
const enrollment = ref<ChartItem[]>([])
const courseType = ref<ChartItem[]>([])

const statCards = computed(() => [
  { label: '学生总数', value: overview.value?.studentCount ?? 0, icon: 'User', color: '#2f6fed' },
  { label: '教师总数', value: overview.value?.teacherCount ?? 0, icon: 'Avatar', color: '#12b886' },
  { label: '班级总数', value: overview.value?.clazzCount ?? 0, icon: 'School', color: '#f59f00' },
  { label: '课程总数', value: overview.value?.courseCount ?? 0, icon: 'Reading', color: '#7048e8' },
  { label: '成绩记录', value: overview.value?.scoreCount ?? 0, icon: 'Medal', color: '#e8590c' },
  { label: '平均分', value: overview.value?.averageScore ?? 0, icon: 'TrendCharts', color: '#0b7285' },
  { label: '及格率(%)', value: overview.value?.passRate ?? 0, icon: 'PieChart', color: '#c2255c' }
])

const palette = ['#2f6fed', '#12b886', '#f59f00', '#7048e8', '#e8590c', '#0b7285', '#c2255c']

const scoreOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 40, right: 20, top: 30, bottom: 30 },
  xAxis: { type: 'category', data: scoreDist.value.map((item) => item.name) },
  yAxis: { type: 'value', name: '人次' },
  series: [
    {
      type: 'bar',
      data: scoreDist.value.map((item) => item.value),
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
  grid: { left: 40, right: 20, top: 30, bottom: 60 },
  xAxis: {
    type: 'category',
    data: classDist.value.map((item) => item.name),
    axisLabel: { rotate: 30, interval: 0 }
  },
  yAxis: { type: 'value', name: '人数' },
  series: [
    {
      type: 'bar',
      data: classDist.value.map((item) => item.value),
      barMaxWidth: 36,
      itemStyle: { borderRadius: [6, 6, 0, 0], color: '#2f6fed' }
    }
  ]
}))

const enrollmentOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 40, right: 20, top: 30, bottom: 30 },
  xAxis: { type: 'category', data: enrollment.value.map((item) => item.name) },
  yAxis: { type: 'value', name: '人数' },
  series: [
    {
      type: 'line',
      smooth: true,
      symbolSize: 8,
      data: enrollment.value.map((item) => item.value),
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
      data: courseType.value.map((item, index) => ({
        name: item.name,
        value: item.value,
        itemStyle: { color: palette[index % palette.length] }
      }))
    }
  ]
}))

async function loadAll(): Promise<void> {
  loading.value = true
  try {
    const [overviewData, scoreData, classData, enrollmentData, courseTypeData] = await Promise.all([
      getOverview(),
      getScoreDistribution(),
      getClassDistribution(),
      getEnrollmentTrend(),
      getCourseTypeDistribution()
    ])
    overview.value = overviewData
    scoreDist.value = scoreData
    classDist.value = classData
    enrollment.value = enrollmentData
    courseType.value = courseTypeData
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
</script>

<template>
  <div v-loading="loading">
    <div class="page-toolbar">
      <div>
        <h3 class="page-title">数据看板</h3>
        <p class="page-subtitle">学生规模、成绩分布与课程结构一览</p>
      </div>
      <div class="spacer"></div>
      <el-button :icon="'Refresh'" @click="loadAll">刷新</el-button>
    </div>

    <el-row :gutter="14">
      <el-col v-for="card in statCards" :key="card.label" :xs="12" :sm="8" :md="6" :lg="3" class="stat-col">
        <div class="page-card stat-card">
          <div class="stat-icon" :style="{ background: card.color + '1a', color: card.color }">
            <el-icon :size="18"><component :is="card.icon" /></el-icon>
          </div>
          <div>
            <div class="stat-label">{{ card.label }}</div>
            <div class="stat-value" :style="{ color: card.color }">{{ card.value }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="14" class="chart-row">
      <el-col :xs="24" :lg="12">
        <div class="page-card">
          <h4 class="chart-title">成绩分段分布</h4>
          <BaseChart :option="scoreOption" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="12">
        <div class="page-card">
          <h4 class="chart-title">班级人数分布</h4>
          <BaseChart :option="classOption" />
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="14" class="chart-row">
      <el-col :xs="24" :lg="14">
        <div class="page-card">
          <h4 class="chart-title">入学年份趋势</h4>
          <BaseChart :option="enrollmentOption" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="10">
        <div class="page-card">
          <h4 class="chart-title">课程类型占比</h4>
          <BaseChart :option="courseTypeOption" />
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.stat-col {
  margin-bottom: 14px;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
}

.stat-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-label {
  color: var(--sms-muted);
  font-size: 12px;
  margin-bottom: 2px;
}

.stat-value {
  font-size: 20px;
  font-weight: 700;
  line-height: 1.2;
}

.chart-row {
  margin-bottom: 14px;
}

.chart-title {
  margin: 0 0 12px;
  font-size: 15px;
  font-weight: 600;
}
</style>
