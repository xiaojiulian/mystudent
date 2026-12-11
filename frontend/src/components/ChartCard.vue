<script setup lang="ts">
import { computed } from 'vue'
import type { EChartsOption } from 'echarts'
import BaseChart from './BaseChart.vue'
import type { ChartItem } from '@/types'

/**
 * 图表卡片（FR-A11Y-10 / FR-RSP-03 / FR-DASH-05）：
 * 图表 + 文本替代（aria-label 摘要）+「查看数据表」等价表格，二者同源。
 */
const props = defineProps<{
  title: string
  /** 图表文本替代摘要（供读屏播报，避免空 aria-label）。 */
  summary: string
  option: EChartsOption
  items: ChartItem[]
  loading?: boolean
  error?: string
  /** 数据表列名，默认「项目 / 数值」。 */
  nameColumn?: string
  valueColumn?: string
}>()

const emit = defineEmits<{
  (e: 'retry'): void
}>()

const isEmpty = computed(() => props.items.length === 0)
</script>

<template>
  <section class="chart-card page-card" :aria-label="title">
    <div class="chart-card-head">
      <h2 class="chart-title">{{ title }}</h2>
    </div>

    <div v-if="loading" class="chart-state" role="status" aria-live="polite">
      <el-skeleton :rows="4" animated />
      <span class="visually-hidden">图表加载中</span>
    </div>
    <el-result v-else-if="error" icon="error" :title="error" sub-title="请重试">
      <template #extra>
        <el-button type="primary" @click="emit('retry')">重试</el-button>
      </template>
    </el-result>
    <template v-else>
      <BaseChart :option="option" :label="summary" :empty="isEmpty" empty-text="暂无数据" />
      <details v-if="!isEmpty" class="chart-table-details">
        <summary>查看数据表</summary>
        <div class="table-scroll">
          <table class="chart-table">
            <caption class="visually-hidden">{{ title }} 数据表</caption>
            <thead>
              <tr>
                <th scope="col">{{ nameColumn ?? '项目' }}</th>
                <th scope="col">{{ valueColumn ?? '数值' }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in items" :key="item.name">
                <td>{{ item.name }}</td>
                <td>{{ item.value }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </details>
    </template>
  </section>
</template>

<style scoped>
.chart-card-head {
  margin-bottom: 12px;
}

.chart-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}

.chart-state {
  min-height: 240px;
}

.chart-table-details {
  margin-top: 10px;
  font-size: 13px;
}

.chart-table-details summary {
  cursor: pointer;
  color: var(--sms-primary-strong);
}

.chart-table {
  width: 100%;
  border-collapse: collapse;
  margin-top: 8px;
}

.chart-table th,
.chart-table td {
  border: 1px solid var(--sms-border);
  padding: 6px 10px;
  text-align: left;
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
</style>
