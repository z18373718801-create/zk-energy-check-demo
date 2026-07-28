<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">异常问题清单</h1>
        <div class="page-subtitle">展示规则触发的异常、判断依据、建议措施和处理状态</div>
      </div>
      <div class="page-actions">
        <el-button :loading="detecting" @click="runRealtimeDetection">实时检测</el-button>
        <el-button type="primary" @click="exportRectificationList">生成整改清单</el-button>
      </div>
    </div>

    <div class="panel panel-body">
      <div class="filter-bar">
        <el-input placeholder="异常编号 / 对象名称" clearable />
        <el-select placeholder="异常类型" clearable>
          <el-option label="用电" value="用电" />
          <el-option label="用水" value="用水" />
          <el-option label="建筑" value="建筑" />
          <el-option label="企业" value="企业" />
        </el-select>
        <el-select placeholder="异常等级" clearable>
          <el-option label="严重" value="严重" />
          <el-option label="中等" value="中等" />
          <el-option label="一般" value="一般" />
        </el-select>
        <el-select placeholder="处理状态" clearable>
          <el-option label="未处理" value="未处理" />
          <el-option label="已确认" value="已确认" />
        </el-select>
        <div>
          <el-button type="primary">查询</el-button>
          <el-button>重置</el-button>
        </div>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard label="异常总数" :value="rows.length" unit="项" trend="实时统计" icon="Warning" color="#ef4444" />
      <MetricCard label="未处理" :value="unhandledCount" unit="项" trend="实时统计" icon="Bell" color="#f59e0b" />
      <MetricCard label="已确认" :value="confirmedCount" unit="项" trend="实时统计" icon="CircleCheck" color="#20b486" />
      <MetricCard label="严重异常" :value="seriousCount" unit="项" trend="动态计算" icon="WarnTriangleFilled" color="#7c3aed" />
    </div>

    <div class="three-grid">
      <BaseChart title="异常类型分布" :height="230" :option="typeOption" />
      <BaseChart title="异常等级分布" :height="230" :option="levelOption" />
      <BaseChart title="处理状态分布" :height="230" :option="statusOption" />
    </div>

    <div class="panel panel-body table-card">
      <div class="section-head">
        <h3 class="panel-title">异常明细</h3>
        <el-button plain type="primary" @click="batchConfirm">批量确认</el-button>
      </div>
      <el-table :data="visibleRows" stripe border>
        <el-table-column prop="code" label="异常编号" width="130" />
        <el-table-column prop="type" label="异常类型" width="100">
          <template #default="{ row }"><el-tag>{{ row.type }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="ruleCode" label="触发规则" width="100" />
        <el-table-column prop="objectName" label="异常对象" min-width="170" />
        <el-table-column prop="time" label="发生时间" width="120" />
        <el-table-column prop="level" label="异常等级" width="100">
          <template #default="{ row }"><el-tag :type="row.level === '严重' ? 'danger' : row.level === '中等' ? 'warning' : 'success'">{{ row.level }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="basis" label="判断依据" min-width="260" />
        <el-table-column prop="suggestion" label="建议措施" min-width="240" />
        <el-table-column prop="status" label="处理状态" width="110">
          <template #default="{ row }"><el-tag :type="row.status === '未处理' ? 'danger' : 'success'">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="150">
          <template #default="{ row }">
            <el-button link type="primary">查看</el-button>
            <el-button link type="primary" @click="confirm(row)">确认</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import { api } from '@/services/api'

const rows = ref<any[]>([])
const detecting = ref(false)

const load = async () => {
  rows.value = await api.getAlerts()
}

onMounted(load)

const unhandledCount = computed(() => rows.value.filter((row) => row.status === '未处理').length)
const confirmedCount = computed(() => rows.value.filter((row) => row.status === '已确认').length)
const seriousCount = computed(() => rows.value.filter((row) => row.level === '严重').length)
const visibleRows = computed(() => rows.value.slice(0, 10))

const countBy = (key: string) => {
  const result: Record<string, number> = {}
  rows.value.forEach((row) => (result[row[key]] = (result[row[key]] || 0) + 1))
  return Object.entries(result).map(([name, value]) => ({ name, value }))
}

const pieSeries = (data: { name: string; value: number }[]) => [{ type: 'pie', radius: ['42%', '70%'], label: { show: false }, labelLine: { show: false }, data }]
const typeOption = computed(() => ({ tooltip: { trigger: 'item' }, legend: { bottom: 0 }, series: pieSeries(countBy('type')) }))
const levelOption = computed(() => ({ tooltip: { trigger: 'item' }, legend: { bottom: 0 }, series: pieSeries(countBy('level')) }))
const statusOption = computed(() => ({ tooltip: { trigger: 'item' }, legend: { bottom: 0 }, series: pieSeries(countBy('status')) }))

const confirm = async (row: any) => {
  await api.confirmAlert(row.id)
  ElMessage.success('异常已确认')
  await load()
}

const batchConfirm = async () => {
  const ids = rows.value.filter((row) => row.status === '未处理').map((row) => row.id)
  await api.batchConfirmAlerts(ids)
  ElMessage.success(`已确认 ${ids.length} 条异常`)
  await load()
}

const runRealtimeDetection = async () => {
  detecting.value = true
  try {
    const result: any = await api.runRealtimeAlertDetection()
    ElMessage.success(result?.message || '实时异常检测已完成')
    await load()
  } finally {
    detecting.value = false
  }
}

const exportRectificationList = async () => {
  await api.exportRectificationList()
  ElMessage.success('整改清单已生成')
}
</script>
