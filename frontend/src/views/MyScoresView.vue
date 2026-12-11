<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import { myScoreReport } from '@/api/score'
import { errorMessage, formatAverage, formatCount, formatScore, DASH } from '@/utils/format'
import { scoreLevel } from '@/utils/constants'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import ChartCard from '@/components/ChartCard.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { ChartItem, Score, ScoreReport } from '@/types'

/** GPA 4.0 制换算表（design.md §10.4 / Q-5）。 */
const GPA_TABLE: { range: string; point: string }[] = [
  { range: '90–100', point: '4.0' },
  { range: '85–89', point: '3.7' },
  { range: '82–84', point: '3.3' },
  { range: '78–81', point: '3.0' },
  { range: '75–77', point: '2.7' },
  { range: '72–74', point: '2.3' },
  { range: '68–71', point: '2.0' },
  { range: '64–67', point: '1.5' },
  { range: '60–63', point: '1.0' },
  { range: '<60', point: '0' }
]

const loading = ref(false)
const error = ref('')
const report = ref<ScoreReport | null>(null)
const selectedTerm = ref('')

const scores = computed<Score[]>(() => report.value?.scores ?? [])

/** 学期选项：取自成绩明细去重，最近的学期在前。 */
const terms = computed<string[]>(() => {
  const set = new Set<string>()
  scores.value.forEach((item) => {
    if (item.examTerm) {
      set.add(item.examTerm)
    }
  })
  return Array.from(set).sort((a, b) => b.localeCompare(a))
})

const filteredScores = computed<Score[]>(() =>
  selectedTerm.value ? scores.value.filter((item) => item.examTerm === selectedTerm.value) : scores.value
)

const scoreCount = computed(() => scores.value.length)

/** 平均分：由明细本地计算；无有效成绩显示「—」（FR-SCO-05）。 */
const averageScore = computed<number | null>(() => {
  const nums = scores.value
    .map((item) => Number(item.score))
    .filter((num) => Number.isFinite(num))
  if (!nums.length) {
    return null
  }
  return nums.reduce((sum, num) => sum + num, 0) / nums.length
})

const summaryCards = computed(() => [
  {
    label: '累计 GPA',
    value: formatAverage(report.value?.gpa),
    hint: '4.0 制，按学分加权，保留 2 位小数（§10.4）',
    icon: 'Medal',
    color: '#2f6fed'
  },
  {
    label: '已获学分',
    value: formatCount(report.value?.totalCredit),
    hint: '成绩 ≥60 的课程学分之和',
    icon: 'Reading',
    color: '#12b886'
  },
  {
    label: '平均分',
    value: formatAverage(averageScore.value),
    hint: '本人全部成绩的平均分，保留 2 位小数',
    icon: 'TrendCharts',
    color: '#0b7285'
  },
  {
    label: '成绩门数',
    value: scoreCount.value > 0 ? formatCount(scoreCount.value) : null,
    hint: '已录入成绩的课程门数',
    icon: 'Tickets',
    color: '#f59f00'
  }
])

/** 成绩趋势：按学期（升序）平均分折线，图表与数据表同源（FR-A11Y-10）。 */
const trendItems = computed<ChartItem[]>(() => {
  const groups = new Map<string, number[]>()
  scores.value.forEach((item) => {
    const num = Number(item.score)
    if (!item.examTerm || !Number.isFinite(num)) {
      return
    }
    const list = groups.get(item.examTerm) ?? []
    list.push(num)
    groups.set(item.examTerm, list)
  })
  return Array.from(groups.entries())
    .sort((a, b) => a[0].localeCompare(b[0]))
    .map(([term, list]) => ({
      name: term,
      value: Math.round((list.reduce((sum, num) => sum + num, 0) / list.length) * 100) / 100
    }))
})

const trendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 20, top: 30, bottom: 40 },
  xAxis: {
    type: 'category',
    data: trendItems.value.map((item) => item.name),
    axisLabel: { interval: 0 }
  },
  yAxis: { type: 'value', name: '平均分', min: 0, max: 100 },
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
    ? `各学期平均分折线图：${trendItems.value.map((item) => `${item.name} ${item.value} 分`).join('，')}`
    : '各学期平均分折线图，暂无数据'
)

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    report.value = await myScoreReport()
    if (!selectedTerm.value && terms.value.length) {
      selectedTerm.value = terms.value[0] ?? ''
    }
  } catch (err) {
    error.value = errorMessage(err, '成绩单加载失败，请重试')
    report.value = null
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <div class="page-card">
      <PageHeader title="我的成绩" description="查看各学期成绩明细、学分、累计 GPA 与成绩趋势。">
        <template #actions>
          <el-button :icon="'Refresh'" :loading="loading" @click="load">刷新</el-button>
        </template>
      </PageHeader>
    </div>

    <AsyncBlock :loading="loading" :error="error" min-height="240px" @retry="load">
      <div class="section-head">
        <h2 class="section-title">成绩汇总</h2>
        <el-popover placement="bottom-end" :width="300" trigger="click">
          <template #reference>
            <el-button link type="primary" :icon="'QuestionFilled'">GPA 换算说明</el-button>
          </template>
          <div class="gpa-help">
            <p class="gpa-help-title">4.0 制 GPA 换算（百分制 → 绩点）</p>
            <table class="gpa-table">
              <caption class="visually-hidden">GPA 4.0 制换算表</caption>
              <thead>
                <tr>
                  <th scope="col">百分制</th>
                  <th scope="col">绩点</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="row in GPA_TABLE" :key="row.range">
                  <td>{{ row.range }}</td>
                  <td>{{ row.point }}</td>
                </tr>
              </tbody>
            </table>
            <p class="gpa-help-note">按学分加权计算；重修取最高绩点（D-17）。</p>
          </div>
        </el-popover>
      </div>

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

      <section class="page-card detail-card" aria-label="成绩明细">
        <div class="section-head">
          <h2 class="section-title">成绩明细</h2>
          <el-select
            v-model="selectedTerm"
            class="term-select"
            placeholder="全部学期"
            clearable
            aria-label="按学期筛选成绩"
          >
            <el-option v-for="item in terms" :key="item" :label="item" :value="item" />
          </el-select>
        </div>
        <div class="table-scroll" role="region" aria-label="成绩明细">
          <el-table :data="filteredScores" border stripe>
            <el-table-column prop="courseName" label="课程" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.courseName ?? DASH }}</template>
            </el-table-column>
            <el-table-column prop="courseNo" label="课程编号" width="130">
              <template #default="{ row }">
                <span class="mono">{{ row.courseNo ?? DASH }}</span>
              </template>
            </el-table-column>
            <el-table-column label="学分" width="90" align="center">
              <template #default="{ row }">{{ row.credit ?? DASH }}</template>
            </el-table-column>
            <el-table-column prop="examTerm" label="学期" width="130">
              <template #default="{ row }">{{ row.examTerm || DASH }}</template>
            </el-table-column>
            <el-table-column label="成绩" width="110" align="center">
              <template #default="{ row }">
                <span class="mono">{{ formatScore(row.score) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="110" align="center">
              <template #default="{ row }">
                <el-tag :type="scoreLevel(row.score).tagType" size="small" effect="plain">
                  {{ scoreLevel(row.score).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ row.remark || DASH }}</template>
            </el-table-column>
            <template #empty>
              <TableEmpty empty-text="暂无成绩记录" />
            </template>
          </el-table>
        </div>
      </section>

      <ChartCard
        title="成绩趋势（按学期平均分）"
        :summary="trendSummary"
        :option="trendOption"
        :items="trendItems"
        name-column="学期"
        value-column="平均分"
      />
    </AsyncBlock>
  </div>
</template>

<style scoped>
.section-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.section-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 14px;
}

.detail-card {
  margin-bottom: 14px;
}

.term-select {
  width: clamp(160px, 22vw, 220px);
}

.gpa-help-title {
  margin: 0 0 8px;
  font-weight: 600;
}

.gpa-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.gpa-table th,
.gpa-table td {
  border: 1px solid var(--sms-border);
  padding: 4px 10px;
  text-align: left;
}

.gpa-help-note {
  margin: 8px 0 0;
  color: var(--sms-muted);
  font-size: 12px;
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

@media (max-width: 1199px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 1023px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
