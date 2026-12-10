<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'

const props = defineProps<{
  option: echarts.EChartsOption
  height?: string
}>()

const chartRef = ref<HTMLDivElement | null>(null)
let chart: echarts.ECharts | null = null

function render(): void {
  if (!chartRef.value) {
    return
  }
  if (!chart) {
    chart = echarts.init(chartRef.value)
  }
  chart.setOption({ backgroundColor: 'transparent', ...props.option }, true)
}

function handleResize(): void {
  chart?.resize()
}

watch(
  () => props.option,
  async () => {
    await nextTick()
    render()
  },
  { deep: true }
)

onMounted(() => {
  render()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
  chart = null
})

defineExpose({ render, resize: handleResize })
</script>

<template>
  <div ref="chartRef" class="chart-box" :style="{ height: height || '320px' }"></div>
</template>
