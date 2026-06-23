<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">项目建议清单</h1>
        <div class="page-subtitle">将 AI 体检发现的问题转化为可跟进的节能项目线索</div>
      </div>
      <el-button type="primary">新建转化跟进</el-button>
    </div>

    <div class="panel panel-body">
      <div class="filter-bar">
        <el-input placeholder="项目名称 / 对象名称" clearable />
        <el-select placeholder="项目类型" clearable>
          <el-option label="空调运行优化" value="空调运行优化" />
          <el-option label="水管网漏损治理" value="水管网漏损治理" />
          <el-option label="中央空调专项诊断" value="中央空调专项诊断" />
        </el-select>
        <el-select placeholder="优先级" clearable>
          <el-option label="高" value="高" />
          <el-option label="中" value="中" />
        </el-select>
        <el-select placeholder="转化状态" clearable>
          <el-option label="待沟通" value="待沟通" />
          <el-option label="已踏勘" value="已踏勘" />
          <el-option label="已立项" value="已立项" />
        </el-select>
        <div>
          <el-button type="primary">查询</el-button>
          <el-button>重置</el-button>
        </div>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard label="项目建议" :value="rows.length" unit="项" trend="+4" icon="Opportunity" color="#0b64d8" />
      <MetricCard label="高优先级" :value="highPriorityCount" unit="项" trend="+2" icon="Flag" color="#ef4444" />
      <MetricCard label="高潜力" :value="highPotentialCount" unit="项" trend="+1" icon="TrendCharts" color="#20b486" />
      <MetricCard label="已立项" :value="startedCount" unit="项" trend="+1" icon="CircleCheck" color="#7c3aed" />
    </div>

    <div class="two-one-grid">
      <div class="panel panel-body">
        <div class="section-head">
          <h3 class="panel-title">重点推荐项目</h3>
          <span class="panel-subtitle">按节能潜力与优先级排序</span>
        </div>
        <SuggestionCards :items="cardItems" />
      </div>
      <BaseChart title="项目潜力与优先级分布" :height="280" :option="projectPieOption" />
    </div>

    <div class="panel panel-body table-card">
      <div class="section-head">
        <h3 class="panel-title">项目建议明细</h3>
      </div>
      <el-table :data="visibleRows" stripe border>
        <el-table-column prop="name" label="项目名称" min-width="260" />
        <el-table-column prop="sourceAlert" label="来源异常" min-width="150" />
        <el-table-column prop="objectName" label="项目对象" min-width="170" />
        <el-table-column prop="type" label="项目类型" min-width="150" />
        <el-table-column prop="investment" label="投资级别" width="100">
          <template #default="{ row }"><el-tag>{{ row.investment }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="potential" label="节能潜力" width="100">
          <template #default="{ row }"><el-tag :type="row.potential === '高' ? 'success' : 'warning'">{{ row.potential }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="estimatedSaving" label="预计节能" width="120">
          <template #default="{ row }">{{ formatSaving(row) }}</template>
        </el-table-column>
        <el-table-column prop="estimatedRate" label="节能率" width="90">
          <template #default="{ row }">{{ row.estimatedRate ?? 0 }}%</template>
        </el-table-column>
        <el-table-column prop="paybackPeriod" label="回收期" width="90">
          <template #default="{ row }">{{ row.paybackPeriod ?? 0 }}年</template>
        </el-table-column>
        <el-table-column prop="partner" label="推荐伙伴" width="110" />
        <el-table-column prop="mode" label="推荐模式" width="110" />
        <el-table-column prop="priority" label="优先级" width="90">
          <template #default="{ row }"><el-tag :type="row.priority === '高' ? 'danger' : 'warning'">{{ row.priority }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="status" label="当前状态" width="110">
          <template #default="{ row }"><el-tag :type="row.status === '已立项' ? 'success' : row.status === '已踏勘' ? 'warning' : 'info'">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="130">
          <template #default>
            <el-button link type="primary">查看</el-button>
            <el-button link type="primary">跟进</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import SuggestionCards from '@/components/SuggestionCards.vue'
import { api } from '@/services/api'

const rows = ref<any[]>([])

onMounted(async () => (rows.value = await api.getProjectSuggestions()))

const highPriorityCount = computed(() => rows.value.filter((row) => row.priority === '高').length)
const highPotentialCount = computed(() => rows.value.filter((row) => row.potential === '高').length)
const startedCount = computed(() => rows.value.filter((row) => row.status === '已立项').length)
const visibleRows = computed(() => rows.value.slice(0, 10))

const cardItems = computed(() =>
  rows.value.slice(0, 3).map((row, index) => ({
    name: row.type,
    desc: row.name,
    energy: formatSaving(row),
    rate: `${row.estimatedRate ?? 0}%`,
    payback: `${row.paybackPeriod ?? 0} 年`,
    icon: index === 1 ? 'Watermelon' : index === 2 ? 'Cpu' : 'Opportunity',
    color: index === 1 ? '#0ea5e9' : index === 2 ? '#7c3aed' : '#69bf3b'
  }))
)

const formatSaving = (row: any) => `${Number(row.estimatedSaving || 0).toLocaleString()} ${row.estimatedSavingUnit || 'kWh'}`

const projectPieOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 8, top: 'center', orient: 'vertical' },
  series: [
    {
      type: 'pie',
      radius: ['42%', '70%'],
      center: ['35%', '50%'],
      data: [
        { name: '高潜力/高优先', value: highPriorityCount.value },
        { name: '高潜力/中优先', value: Math.max(highPotentialCount.value - highPriorityCount.value, 1) },
        { name: '已踏勘', value: rows.value.filter((row) => row.status === '已踏勘').length },
        { name: '已立项', value: startedCount.value }
      ]
    }
  ]
}))
</script>
