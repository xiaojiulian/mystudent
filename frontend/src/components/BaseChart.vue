<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'

/**
 * ECharts 封装（FR-A11Y-10 / FR-RSP-03 / FR-DASH-05）：
 * - ResizeObserver 监听容器尺寸（侧栏折叠、栅格变化都会触发），不依赖 window.resize；
 * - 容器 role="img" + aria-label 摘要（文本替代）；
 * - 空数据时显示占位而非空白图。
 */
const props = defineProps<{
  option: echarts.EChartsOption
  height?: string
  /** 图表用途/摘要，供读屏播报（必填，避免空 aria-label）。 */
  label: string
  /** 是否无数据（显示占位说明）。 */
  empty?: boolean
  emptyText?: string
}>()

const chartRef = ref<HTMLDivElement | null>(null)
let chart: echarts.ECharts | null = null
let observer: ResizeObserver | null = null

function render(): void {
  if (!chartRef.value || props.empty) {
    return
  }
  if (!chart) {
    chart = echarts.init(chartRef.value)
  }
  chart.setOption({ backgroundColor: 'transparent', ...props.option }, true)
}

function resize(): void {
  chart?.resize()
}

watch(
  () => props.option,
  async () => {
    await nextTickRender()
  },
  { deep: true }
)

watch(
  () => props.empty,
  async (isEmpty) => {
    if (isEmpty) {
      chart?.clear()
    } else {
      await nextTickRender()
    }
  }
)

async function nextTickRender(): Promise<void> {
  await Promise.resolve()
  requestAnimationFrame(() => {
    render()
    resize()
  })
}

onMounted(() => {
  render()
  if (chartRef.value) {
    observer = new ResizeObserver(() => resize())
    observer.observe(chartRef.value)
  }
})

onBeforeUnmount(() => {
  observer?.disconnect()
  observer = null
  chart?.dispose()
  chart = null
})

defineExpose({ render, resize })
</script>

<template>
  <div class="chart-wrap">
    <div
      v-show="!empty"
      ref="chartRef"
      class="chart-box"
      role="img"
      :aria-label="label"
      :style="{ height: height || '320px' }"
    ></div>
    <div v-if="empty" class="chart-empty" role="status">
      <el-empty :description="emptyText ?? '暂无数据'" :image-size="80" />
    </div>
  </div>
</template>

<style scoped>
.chart-wrap {
  width: 100%;
}

.chart-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 240px;
}
</style>
