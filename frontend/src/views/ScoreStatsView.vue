<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { EChartsOption } from 'echarts'
import { scoreStats, scoreTerms } from '@/api/score'
import { courseOptions } from '@/api/course'
import { classOptions } from '@/api/clazz'
import { errorMessage, formatAverage, formatCount, formatRate, formatScore, DASH } from '@/utils/format'
import { saveBlob, timestampedName } from '@/utils/download'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import ChartCard from '@/components/ChartCard.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { ChartItem, OptionItem, ScoreStats } from '@/types'

/** 统计维度（PG-16 / §7.6.5）：按课程 course / 按班级 clazz / 课程+班级 both。 */
const dimension = ref('course')
const filters = reactive<{ courseId?: number; clazzId?: number; examTerm: string }>({
  courseId: undefined,
  clazzId: undefined,
  examTerm: ''
})

const courseList = ref<OptionItem[]>([])
const clazzList = ref<OptionItem[]>([])
const terms = ref<string[]>([])

const loading = ref(false)
const error = ref('')
const stats = ref<ScoreStats | null>(null)

const dimensionLabel = computed(() => {
  if (dimension.value === 'clazz') {
    return '按班级'
  }
  if (dimension.value === 'both') {
    return '课程 + 班级'
  }
  return '按课程'
})

const includeCourse = computed(() => dimension.value === 'course' || dimension.value === 'both')
const includeClazz = computed(() => dimension.value === 'clazz' || dimension.value === 'both')

/** 当前筛选条件（只取与所选维度相关的参数，等价于「同时传两个参数」）。 */
const params = computed<{ courseId?: number; clazzId?: number; examTerm?: string }>(() => {
  const value: { courseId?: number; clazzId?: number; examTerm?: string } = {}
  if (includeCourse.value && filters.courseId !== undefined) {
    value.courseId = filters.courseId
  }
  if (includeClazz.value && filters.clazzId !== undefined) {
    value.clazzId = filters.clazzId
  }
  if (filters.examTerm) {
    value.examTerm = filters.examTerm
  }
  return value
})

const distribution = computed<ChartItem[]>(() => stats.value?.distribution ?? [])
const ranking = computed(() => stats.value?.ranking ?? [])

/** 是否已有有效成绩数据；无数据时所有指标渲染「—」，不显示 0（FR-SCO-08 / IF-10）。 */
const hasData = computed(() => Boolean(stats.value && stats.value.total > 0))

function scoreValue(value: number | null | undefined): number | null {
  if (value === null || value === undefined) {
    return null
  }
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

/** 最高/最低分取自排名首尾（ranking 按名次升序，即成绩降序）。 */
const maxScore = computed<number | null>(() => {
  if (!hasData.value) {
    return null
  }
  return scoreValue(ranking.value[0]?.score)
})

const minScore = computed<number | null>(() => {
  if (!hasData.value || !ranking.value.length) {
    return null
  }
  return scoreValue(ranking.value[ranking.value.length - 1]?.score)
})

const metrics = computed(() => [
  {
    label: '参考人数',
    value: hasData.value ? formatCount(stats.value?.total) : null,
    hint: '当前筛选范围内的有效成绩记录数',
    icon: 'User',
    color: '#2f6fed'
  },
  {
    label: '平均分',
    value: hasData.value ? formatAverage(stats.value?.average) : null,
    hint: 'Σscore / N，保留 2 位小数',
    icon: 'TrendCharts',
    color: '#0b7285'
  },
  {
    label: '最高分',
    value: hasData.value ? formatScore(maxScore.value) : null,
    hint: '当前范围内最高成绩',
    icon: 'Top',
    color: '#12b886'
  },
  {
    label: '最低分',
    value: hasData.value ? formatScore(minScore.value) : null,
    hint: '当前范围内最低成绩',
    icon: 'Bottom',
    color: '#f59f00'
  },
  {
    label: '及格率',
    value: hasData.value ? formatRate(stats.value?.passRate) : null,
    hint: '成绩 ≥60 的记录占比（60 分计及格）',
    icon: 'PieChart',
    color: '#c2255c'
  }
])

const palette = ['#2f6fed', '#12b886', '#f59f00', '#7048e8', '#e8590c']

const distributionOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 20, top: 30, bottom: 40 },
  xAxis: {
    type: 'category',
    data: distribution.value.map((item) => item.name),
    axisLabel: { interval: 0 }
  },
  yAxis: { type: 'value', name: '人次' },
  series: [
    {
      type: 'bar',
      data: distribution.value.map((item) => item.value),
      barMaxWidth: 48,
      itemStyle: {
        borderRadius: [6, 6, 0, 0],
        color: (item: { dataIndex: number }) => palette[item.dataIndex % palette.length]
      }
    }
  ]
}))

const distributionSummary = computed(() =>
  distribution.value.length
    ? `分数段分布柱状图，共 ${distribution.value.length} 个分段：${distribution.value
        .map((item) => `${item.name} ${item.value} 人次`)
        .join('，')}`
    : '分数段分布柱状图，暂无数据'
)

async function loadRefs(): Promise<void> {
  try {
    const [courses, clazzes, termList] = await Promise.all([courseOptions(), classOptions(), scoreTerms()])
    courseList.value = courses
    clazzList.value = clazzes
    terms.value = termList
  } catch {
    // 选项加载失败不阻断统计主流程
  }
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    stats.value = await scoreStats(params.value)
  } catch (err) {
    error.value = errorMessage(err, '统计加载失败，请重试')
    stats.value = null
  } finally {
    loading.value = false
  }
}

function reset(): void {
  dimension.value = 'course'
  filters.courseId = undefined
  filters.clazzId = undefined
  filters.examTerm = ''
  void load()
}

function optionLabel(list: OptionItem[], id?: number): string {
  if (id === undefined) {
    return '全部'
  }
  return list.find((item) => item.id === id)?.label ?? String(id)
}

/** 前端生成 CSV（后端无统计导出接口）：BOM + 统计表 + 排名表（§13.4）。 */
function exportStats(): void {
  if (!stats.value || !hasData.value) {
    ElMessage.warning('当前条件下没有可导出的数据')
    return
  }
  const escape = (value: unknown) => `"${String(value ?? '').replace(/"/g, '""')}"`
  const data = stats.value
  const rows: (string | number)[][] = [['成绩统计', '']]
  rows.push(['统计维度', dimensionLabel.value])
  if (includeCourse.value) {
    rows.push(['课程', optionLabel(courseList.value, filters.courseId)])
  }
  if (includeClazz.value) {
    rows.push(['班级', optionLabel(clazzList.value, filters.clazzId)])
  }
  rows.push(['学期', filters.examTerm || '全部'])
  rows.push([])
  rows.push(['指标', '数值'])
  rows.push(['参考人数', data.total])
  rows.push(['平均分', formatAverage(data.average)])
  rows.push(['最高分', formatScore(maxScore.value)])
  rows.push(['最低分', formatScore(minScore.value)])
  rows.push(['及格率', formatRate(data.passRate)])
  rows.push([])
  rows.push(['排名', '学号', '姓名', '成绩'])
  ranking.value.forEach((item) => {
    rows.push([item.rank, item.studentNo ?? '', item.studentName ?? '', formatScore(item.score)])
  })
  const csv = `﻿${rows.map((row) => row.map(escape).join(',')).join('\r\n')}`
  saveBlob(new Blob([csv], { type: 'text/csv;charset=utf-8' }), timestampedName('成绩统计', 'csv'))
}

onMounted(async () => {
  await Promise.all([load(), loadRefs()])
})
</script>

<template>
  <div>
    <div class="page-card">
      <PageHeader title="成绩统计" description="按课程 / 班级 / 课程+班级汇总平均分、最高最低分、及格率、分数段分布与排名。">
        <template #actions>
          <el-button :icon="'Download'" :disabled="!hasData || loading" @click="exportStats">导出 CSV</el-button>
          <el-button :icon="'Refresh'" :loading="loading" @click="load">刷新</el-button>
        </template>
      </PageHeader>

      <div class="page-toolbar" role="search">
        <el-radio-group v-model="dimension" aria-label="统计维度" @change="load">
          <el-radio-button value="course">按课程</el-radio-button>
          <el-radio-button value="clazz">按班级</el-radio-button>
          <el-radio-button value="both">课程 + 班级</el-radio-button>
        </el-radio-group>
        <el-select
          v-if="includeCourse"
          v-model="filters.courseId"
          class="toolbar-field-sm"
          placeholder="全部课程"
          clearable
          filterable
          aria-label="按课程筛选"
          @change="load"
        >
          <el-option v-for="item in courseList" :key="item.id" :label="item.label" :value="item.id" />
        </el-select>
        <el-select
          v-if="includeClazz"
          v-model="filters.clazzId"
          class="toolbar-field-sm"
          placeholder="全部班级"
          clearable
          aria-label="按班级筛选"
          @change="load"
        >
          <el-option v-for="item in clazzList" :key="item.id" :label="item.label" :value="item.id" />
        </el-select>
        <el-select
          v-model="filters.examTerm"
          class="toolbar-field-sm"
          placeholder="全部学期"
          clearable
          aria-label="按学期筛选"
          @change="load"
        >
          <el-option v-for="item in terms" :key="item" :label="item" :value="item" />
        </el-select>
        <el-button type="primary" :icon="'Search'" @click="load">查询</el-button>
        <el-button :icon="'Refresh'" @click="reset">重置</el-button>
      </div>
    </div>

    <AsyncBlock :loading="loading" :error="error" min-height="240px" @retry="load">
      <h2 class="section-title">统计指标</h2>
      <div class="stat-grid">
        <StatCard
          v-for="card in metrics"
          :key="card.label"
          :label="card.label"
          :value="card.value"
          :hint="card.hint"
          :icon="card.icon"
          :color="card.color"
        />
      </div>

      <ChartCard
        title="分数段分布"
        :summary="distributionSummary"
        :option="distributionOption"
        :items="distribution"
        name-column="分数段"
        value-column="人次"
      />

      <section class="page-card ranking-card" aria-label="成绩排名">
        <h2 class="section-title">成绩排名</h2>
        <div class="table-scroll" role="region" aria-label="成绩排名">
          <el-table :data="ranking" border stripe>
            <el-table-column prop="rank" label="名次" width="90" align="center" />
            <el-table-column prop="studentNo" label="学号" width="140">
              <template #default="{ row }">
                <span class="mono">{{ row.studentNo ?? DASH }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="studentName" label="姓名" min-width="120">
              <template #default="{ row }">{{ row.studentName ?? DASH }}</template>
            </el-table-column>
            <el-table-column label="成绩" width="120" align="center">
              <template #default="{ row }">
                <span class="mono">{{ formatScore(row.score) }}</span>
              </template>
            </el-table-column>
            <template #empty>
              <TableEmpty empty-text="当前条件下暂无成绩数据" />
            </template>
          </el-table>
        </div>
      </section>
    </AsyncBlock>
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
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 14px;
}

.ranking-card {
  margin-top: 14px;
}

@media (max-width: 1199px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 1023px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
