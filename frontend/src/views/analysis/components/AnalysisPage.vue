<template>
  <div class="page analysis-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ title }}</h1>
        <div class="page-subtitle">{{ subtitle }}</div>
      </div>
      <el-button type="primary" :icon="Download">导出数据表</el-button>
    </div>

    <div class="panel panel-body">
      <div class="analysis-filter">
        <el-select v-model="object" placeholder="分析对象">
          <el-option label="全部对象" value="" />
          <el-option v-for="item in objectOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-date-picker v-model="dateRange" type="monthrange" range-separator="至" start-placeholder="开始月份" end-placeholder="结束月份" />
        <el-select v-model="granularity" placeholder="数据粒度">
          <el-option label="小时" value="小时" />
          <el-option label="日" value="日" />
          <el-option label="月" value="月" />
        </el-select>
        <el-select v-model="compare" placeholder="对比方式">
          <el-option label="同比" value="同比" />
          <el-option label="环比" value="环比" />
          <el-option label="同类对标" value="同类对标" />
        </el-select>
        <div>
          <el-button type="primary" :loading="loading" @click="loadAnalysis">查询</el-button>
          <el-button>重置</el-button>
        </div>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard v-for="metric in metrics" :key="metric.label" v-bind="metric" />
    </div>

    <div class="analysis-grid">
      <BaseChart :title="trendTitle" :height="260" :option="trendOption" />
      <BaseChart :title="compareTitle" :height="260" :option="compareOption" />
      <div class="panel panel-body">
        <div class="section-head">
          <h3 class="panel-title">{{ rankTitle }}</h3>
          <span class="panel-subtitle">{{ mode === 'water' ? '单位：m3' : '单位：kWh' }}</span>
        </div>
        <RankList :items="rankRows" :color="mode === 'water' ? '#12b8c8' : '#0b64d8'" :limit="10" />
      </div>
    </div>

    <div class="panel panel-body table-card">
      <div class="section-head">
        <h3 class="panel-title">能耗明细</h3>
        <el-radio-group v-model="dimension" size="small">
          <el-radio-button label="总览" />
          <el-radio-button label="分项" />
          <el-radio-button label="异常" />
        </el-radio-group>
      </div>
      <el-table :data="visibleTableRows" stripe border>
        <el-table-column prop="month" label="时间" width="120" />
        <el-table-column prop="electricity" label="用电量(kWh)" />
        <el-table-column prop="water" label="用水量(m3)" />
        <el-table-column prop="gas" label="用气量(m3)" />
        <el-table-column prop="carbon" label="碳排估算(tCO2)" />
        <el-table-column label="趋势" width="100">
          <template #default="{ $index }">
            <span :class="$index % 3 === 0 ? 'status-warn' : 'status-good'">{{ $index % 3 === 0 ? '需关注' : '正常' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default>
            <el-button link type="primary">查看曲线</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Download } from '@element-plus/icons-vue'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import RankList from '@/components/RankList.vue'
import { api } from '@/services/api'

const props = defineProps<{ title: string; subtitle: string; mode: 'electricity' | 'water' | 'energy' }>()
const object = ref('')
const dateRange = ref<any>('')
const granularity = ref('月')
const compare = ref('同比')
const dimension = ref('总览')
const tableRows = ref<any[]>([])
const rankRowsData = ref<any[]>([])
const summary = ref<any>({})
const nightWeekend = ref<any>({})
const buildings = ref<any[]>([])
const enterprises = ref<any[]>([])
const loading = ref(false)

onMounted(async () => {
  const [buildingData, enterpriseData] = await Promise.all([api.getBuildings(), api.getEnterprises()])
  buildings.value = buildingData
  enterprises.value = enterpriseData
  const first = buildingData[0]
  if (first) object.value = `building:${first.id}`
  await loadAnalysis()
})

const objectOptions = computed(() => [
  ...buildings.value.map((item) => ({ label: item.name, value: `building:${item.id}` })),
  ...enterprises.value.map((item) => ({ label: item.name, value: `enterprise:${item.id}` }))
])

const energyType = computed(() => (props.mode === 'water' ? 'water' : props.mode === 'energy' ? 'energy' : 'electricity'))
const granularityCode = computed(() => (granularity.value === '小时' ? 'hour' : granularity.value === '日' ? 'day' : 'month'))

const filterParams = computed(() => {
  const params: Record<string, any> = {
    energyType: energyType.value,
    granularity: granularityCode.value
  }
  if (object.value) {
    const [objectType, id] = object.value.split(':')
    params.objectType = objectType
    if (objectType === 'building') params.buildingId = id
    if (objectType === 'enterprise') params.enterpriseId = id
  }
  if (Array.isArray(dateRange.value) && dateRange.value.length === 2) {
    params.startDate = formatDate(dateRange.value[0])
    params.endDate = formatDate(dateRange.value[1])
  } else {
    params.startDate = '2025-01-01'
    params.endDate = '2025-12-31'
  }
  return params
})

const formatDate = (value: Date) => {
  const month = `${value.getMonth() + 1}`.padStart(2, '0')
  const day = `${value.getDate()}`.padStart(2, '0')
  return `${value.getFullYear()}-${month}-${day}`
}

const loadAnalysis = async () => {
  loading.value = true
  try {
    const params = filterParams.value
    const [summaryData, trendData, topData, nightData] = await Promise.all([
      api.getAnalysisSummary(params),
      api.getAnalysisTrend(params),
      api.getAnalysisTop(params),
      api.getNightWeekend(params)
    ])
    summary.value = summaryData
    nightWeekend.value = nightData
    tableRows.value = trendData.map((item: any) => ({
      ...item,
      month: item.month || item.label,
      electricity: Number(item.electricity || 0),
      water: Number(item.water || 0),
      gas: Number(item.gas || 0),
      carbon: Number(item.carbon || 0)
    }))
    rankRowsData.value = topData
  } finally {
    loading.value = false
  }
}

const metrics = computed(() => {
  if (props.mode === 'water') {
    return [
      { label: '周期用水', value: formatNumber(summary.value.totalWater), unit: 'm3', trend: trendText(summary.value.mom), icon: 'Watermelon', color: '#0ea5e9' },
      { label: '夜间用水占比', value: nightWeekend.value.nightRatio ?? 0, unit: '%', trend: '需关注', icon: 'Warning', color: '#f59e0b' },
      { label: '周末用水占比', value: nightWeekend.value.weekendRatio ?? 0, unit: '%', trend: trendText(summary.value.yoy, '同比'), icon: 'Calendar', color: '#20b486' },
      { label: '单位面积水耗', value: summary.value.unitAreaWater ?? '--', unit: 'm3/m2', trend: '动态计算', icon: 'Histogram', color: '#7c3aed' }
    ]
  }
  if (props.mode === 'energy') {
    return [
      { label: '综合能耗', value: summary.value.comprehensiveEnergy ?? 0, unit: 'tce', trend: trendText(summary.value.mom), icon: 'DataBoard', color: '#0b64d8' },
      { label: '能源费用', value: summary.value.energyCost ?? 0, unit: '万元', trend: '按单价估算', icon: 'Money', color: '#20b486' },
      { label: '碳排估算', value: summary.value.totalCarbon ?? 0, unit: 'tCO2', trend: trendText(summary.value.yoy, '同比'), icon: 'Promotion', color: '#f59e0b' },
      { label: '单位产值能耗', value: summary.value.unitOutputEnergy ?? '--', unit: 'kWh/万元', trend: '企业适用', icon: 'Warning', color: '#ef4444' }
    ]
  }
  return [
    { label: '周期用电', value: formatNumber(summary.value.totalElectricity), unit: 'kWh', trend: trendText(summary.value.mom), icon: 'Lightning', color: '#0b64d8' },
    { label: '夜间用电占比', value: nightWeekend.value.nightRatio ?? 0, unit: '%', trend: '高于阈值', icon: 'Moon', color: '#f59e0b' },
    { label: '周末用电占比', value: nightWeekend.value.weekendRatio ?? 0, unit: '%', trend: '需关注', icon: 'Calendar', color: '#7c3aed' },
    { label: '单位面积电耗', value: summary.value.unitAreaElectricity ?? '--', unit: 'kWh/m2', trend: '动态计算', icon: 'Histogram', color: '#20b486' }
  ]
})

const formatNumber = (value: any) => {
  const numeric = Number(value || 0)
  return Number.isFinite(numeric) ? numeric.toLocaleString('zh-CN', { maximumFractionDigits: 1 }) : '--'
}

const trendText = (value: any, label = '环比') => {
  if (value === null || value === undefined || value === '') return `${label} --`
  const numeric = Number(value)
  return `${label} ${numeric >= 0 ? '↑' : '↓'} ${Math.abs(numeric)}%`
}

const trendTitle = computed(() => (props.mode === 'water' ? '近12月用水趋势' : props.mode === 'energy' ? '综合能耗与碳排趋势' : '近12月用电趋势'))
const compareTitle = computed(() => (props.mode === 'energy' ? '能源结构占比' : '工作日/周末/夜间对比'))
const rankTitle = computed(() => (props.mode === 'water' ? '用水对象 TOP10' : props.mode === 'energy' ? '综合能耗对象 TOP10' : '用电对象 TOP10'))

const trendOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  legend: { top: 0 },
  grid: { left: 50, right: 20, top: 38, bottom: 30 },
  xAxis: { type: 'category', data: tableRows.value.map((item) => item.month || item.label) },
  yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed' } } },
  series:
    props.mode === 'water'
      ? [{ name: '用水量', type: 'line', smooth: true, areaStyle: { opacity: 0.08 }, data: tableRows.value.map((item) => item.water), color: '#12b8c8' }]
      : props.mode === 'energy'
        ? [
            { name: '综合能耗', type: 'bar', data: tableRows.value.map((item) => Math.round(item.electricity / 1000 + item.gas / 10)), color: '#0b64d8' },
            { name: '碳排', type: 'line', smooth: true, data: tableRows.value.map((item) => item.carbon), color: '#20b486' }
          ]
        : [{ name: '用电量', type: 'line', smooth: true, areaStyle: { opacity: 0.08 }, data: tableRows.value.map((item) => item.electricity), color: '#0b64d8' }]
}))

const compareOption = computed(() =>
  props.mode === 'energy'
    ? {
        tooltip: { trigger: 'item' },
        legend: { right: 8, top: 'center', orient: 'vertical' },
        series: [{ type: 'pie', radius: ['42%', '72%'], center: ['35%', '50%'], label: { show: false }, labelLine: { show: false }, data: [{ name: '电力', value: 72 }, { name: '水', value: 8 }, { name: '天然气', value: 16 }, { name: '其他', value: 4 }] }]
      }
    : {
        tooltip: { trigger: 'axis' },
        legend: { top: 0 },
        grid: { left: 44, right: 20, top: 38, bottom: 30 },
        xAxis: { type: 'category', data: ['工作日', '周末', '夜间', '开放时段', '非开放时段'] },
        yAxis: { type: 'value' },
        series: [
          { name: props.mode === 'water' ? '用水量' : '用电量', type: 'bar', data: props.mode === 'water' ? [summary.value.totalWater || 0, nightWeekend.value.weekendValue || 0, nightWeekend.value.nightValue || 0, summary.value.totalWater || 0, nightWeekend.value.nightValue || 0] : [summary.value.totalElectricity || 0, nightWeekend.value.weekendValue || 0, nightWeekend.value.nightValue || 0, summary.value.totalElectricity || 0, nightWeekend.value.nightValue || 0], color: props.mode === 'water' ? '#12b8c8' : '#0b64d8' }
        ]
      }
)

const rankRows = computed(() => rankRowsData.value.slice(0, 10).map((item) => ({ name: item.name, value: Number(item.value || 0) })))
const visibleTableRows = computed(() => tableRows.value.slice(0, 12))
</script>

<style scoped>
.analysis-filter {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

.analysis-filter :deep(.el-input),
.analysis-filter :deep(.el-select) {
  flex: 1 1 180px;
  min-width: 160px;
  max-width: 280px;
}

.analysis-filter :deep(.el-date-editor) {
  flex: 1 1 320px;
  min-width: 260px;
  max-width: 460px;
}

.analysis-filter > div:last-child {
  flex: 0 0 auto;
  display: flex;
  gap: 10px;
}

.analysis-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) 380px;
  gap: 16px;
}

@media (max-width: 1280px) {
  .analysis-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .analysis-grid {
    grid-template-columns: 1fr;
  }

  .analysis-filter :deep(.el-input),
  .analysis-filter :deep(.el-select),
  .analysis-filter :deep(.el-date-editor),
  .analysis-filter > div:last-child {
    width: 100%;
    max-width: none;
  }
}
</style>
