<template>
  <div class="page dashboard-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">首页 <el-icon><InfoFilled /></el-icon></h1>
        <div class="page-subtitle">更新时间：{{ dashboard.updateTime || '--' }}</div>
      </div>
      <el-button type="primary" :icon="Refresh" :loading="loading" @click="loadDashboard">刷新数据</el-button>
    </div>

    <div class="metric-grid dense">
      <MetricCard v-for="metric in metrics" :key="metric.label" v-bind="metric" />
    </div>

    <div class="dashboard-main">
      <div class="chart-grid">
        <BaseChart title="近30日用电趋势" subtitle="单位：kWh" :height="250" :option="electricityOption" />
        <BaseChart title="近30日用水趋势" subtitle="单位：m3" :height="250" :option="waterOption" />
      </div>
      <div class="panel panel-body">
        <div class="section-head">
          <h3 class="panel-title">建筑能耗 TOP10</h3>
          <span class="panel-subtitle">单位：kWh</span>
        </div>
        <RankList :items="buildingRank" :limit="10" />
      </div>
    </div>

    <div class="three-grid">
      <div class="panel panel-body">
        <div class="section-head">
          <h3 class="panel-title">企业能耗 TOP10</h3>
          <span class="panel-subtitle">单位：kWh</span>
        </div>
        <RankList :items="enterpriseRank" color="#12b8c8" :limit="10" />
      </div>
      <BaseChart title="异常类型分布" :height="260" :option="alertPieOption" />
      <BaseChart title="体检等级分布" :height="260" :option="gradePieOption" />
    </div>

    <div class="panel panel-body table-card">
      <div class="section-head">
        <h3 class="panel-title">最新告警 / 活动</h3>
        <el-button link type="primary" @click="router.push('/data-analysis/alerts')">查看更多</el-button>
      </div>
      <el-table :data="activityRows" size="small">
        <el-table-column prop="time" label="时间" width="170" />
        <el-table-column prop="type" label="类型" width="110" />
        <el-table-column prop="level" label="级别" width="90">
          <template #default="{ row }">
            <el-tag :type="row.level === '高' || row.level === '严重' ? 'danger' : row.level === '中' || row.level === '中等' ? 'warning' : 'success'">{{ row.level }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="300" />
        <el-table-column prop="objectName" label="关联对象" width="180" />
        <el-table-column prop="source" label="来源" width="130" />
        <el-table-column prop="status" label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.status === '未处理' ? 'danger' : row.status === '处理中' ? 'warning' : 'success'">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { InfoFilled, Refresh } from '@element-plus/icons-vue'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import RankList from '@/components/RankList.vue'
import { api } from '@/services/api'

const dashboard = ref<any>({ metrics: [], monthlyEnergy: [], hourlyEnergy: [], alerts: [], reports: [], buildingRank: [], enterpriseRank: [], alertDistribution: [], gradeDistribution: [] })
const loading = ref(false)
const router = useRouter()

const loadDashboard = async () => {
  loading.value = true
  try {
    dashboard.value = await api.getDashboard()
  } finally {
    loading.value = false
  }
}

onMounted(loadDashboard)

const metrics = computed(() => {
  const base = dashboard.value.metrics || []
  const icons = ['User', 'OfficeBuilding', 'School', 'Monitor', 'TrendCharts', 'Lightning', 'Watermelon', 'Warning']
  const colors = ['#0b64d8', '#2f80ed', '#12b8c8', '#6366f1', '#4caf50', '#1f6fff', '#0ea5e9', '#ff6b35']
  const cards = base.map((item: any, index: number) => ({ ...item, icon: icons[index] || 'DataBoard', color: colors[index] || '#0b64d8' }))
  cards.push({ label: '碳排估算', value: dashboard.value.carbonTotal || 0, unit: 'tCO2e', trend: '实时统计', icon: 'Promotion', color: '#12b8c8' })
  cards.push({ label: '项目建议数量', value: dashboard.value.suggestionCount || 0, unit: '个', trend: '实时统计', icon: 'Opportunity', color: '#69bf3b' })
  return cards
})

const hourly = computed(() => (dashboard.value.hourlyEnergy || []).slice(-30))

const electricityOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 54, right: 22, top: 34, bottom: 34 },
  xAxis: { type: 'category', data: hourly.value.map((item: any) => item.time?.slice(5, 10) || item.month), boundaryGap: false },
  yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed', color: '#dfe8f5' } } },
  series: [{ name: '用电量', type: 'line', smooth: true, symbolSize: 6, areaStyle: { opacity: 0.08 }, data: hourly.value.map((item: any) => item.electricity), color: '#0b64d8' }]
}))

const waterOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 22, top: 34, bottom: 34 },
  xAxis: { type: 'category', data: hourly.value.map((item: any) => item.time?.slice(5, 10) || item.month), boundaryGap: false },
  yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed', color: '#dfe8f5' } } },
  series: [{ name: '用水量', type: 'line', smooth: true, symbolSize: 5, areaStyle: { opacity: 0.08 }, data: hourly.value.map((item: any) => item.water), color: '#12b8c8' }]
}))

const buildingRank = computed(() =>
  (dashboard.value.buildingRank || []).map((item: any) => ({ name: item.name, value: Number(item.value || 0) }))
)

const enterpriseRank = computed(() =>
  (dashboard.value.enterpriseRank || []).map((item: any) => ({ name: item.name, value: Number(item.value || 0) }))
)

const alertPieOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 8, top: 'center', orient: 'vertical' },
  series: [
    {
      type: 'pie',
      radius: ['45%', '70%'],
      center: ['36%', '50%'],
      label: { show: false },
      labelLine: { show: false },
      data: dashboard.value.alertDistribution || []
    }
  ]
}))

const gradePieOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 8, top: 'center', orient: 'vertical' },
  series: [
    {
      type: 'pie',
      radius: ['48%', '72%'],
      center: ['36%', '50%'],
      label: { show: false },
      labelLine: { show: false },
      data: dashboard.value.gradeDistribution || []
    }
  ]
}))

const activityRows = computed(() =>
  [
    ...dashboard.value.alerts.map((alert: any) => ({
      time: alert.time,
      type: '能耗异常',
      level: alert.level,
      title: `${alert.objectName}${alert.type}异常：${alert.basis}`,
      objectName: alert.objectName,
      source: '综合诊断',
      status: alert.status
    })),
    ...dashboard.value.reports.slice(0, 2).map((report: any) => ({
      time: report.createdAt,
      type: '系统通知',
      level: '低',
      title: `体检报告已生成：${report.name}`,
      objectName: report.objectName,
      source: '报告中心',
      status: report.status === '可下载' ? '已完成' : '处理中'
    }))
  ].slice(0, 8)
)
</script>

<style scoped>
.page-title {
  display: flex;
  align-items: center;
  gap: 6px;
}

.dashboard-main {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(420px, 0.65fr);
  gap: 16px;
}

@media (max-width: 1180px) {
  .dashboard-main {
    grid-template-columns: 1fr;
  }
}
</style>
