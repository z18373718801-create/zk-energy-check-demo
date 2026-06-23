<template>
  <div class="panel chart-panel">
    <div class="chart-head">
      <div>
        <h3>{{ title }}</h3>
        <p v-if="subtitle">{{ subtitle }}</p>
      </div>
      <slot name="extra" />
    </div>
    <div ref="chartEl" class="chart"></div>
  </div>
</template>

<script setup lang="ts">
import * as echarts from 'echarts'
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'

const props = defineProps<{
  title: string
  subtitle?: string
  option: Record<string, unknown>
  height?: number
}>()

const chartEl = ref<HTMLDivElement>()
let chart: echarts.ECharts | undefined

const render = () => {
  if (!chartEl.value) return
  chart ||= echarts.init(chartEl.value)
  chart.setOption(props.option, true)
}

const resize = () => chart?.resize()

onMounted(() => {
  render()
  window.addEventListener('resize', resize)
})

watch(() => props.option, render, { deep: true })

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  chart?.dispose()
})
</script>

<style scoped>
.chart-panel {
  padding: 16px;
}

.chart-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
}

h3 {
  margin: 0;
  font-size: 16px;
}

p {
  margin: 5px 0 0;
  color: var(--zk-muted);
  font-size: 12px;
}

.chart {
  width: 100%;
  height: v-bind("`${height || 280}px`");
}
</style>
