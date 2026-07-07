<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">体检结果</h1>
        <div class="page-subtitle">展示数据质量、体检评分、等级和报告状态</div>
      </div>
      <div class="page-actions">
        <el-button @click="api.exportResource('check-tasks')">导出结果</el-button>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard label="体检任务" :value="rows.length" unit="个" trend="实时统计" icon="FirstAidKit" color="#0b64d8" />
      <MetricCard label="平均评分" :value="avgScore" unit="分" trend="实时统计" icon="Medal" color="#20b486" />
      <MetricCard label="异常问题" :value="activeAlerts.length" unit="项" trend="实时统计" icon="Warning" color="#f59e0b" />
      <MetricCard label="推荐项目" :value="activeSuggestions.length" unit="项" trend="实时统计" icon="Opportunity" color="#7c3aed" />
    </div>

    <div class="panel panel-body table-card">
      <div class="section-head result-table-head">
        <div>
          <h3 class="panel-title">体检结果列表</h3>
          <div class="panel-subtitle">共 {{ filteredRows.length }} 条记录</div>
        </div>
      </div>
      <div class="result-filter">
        <el-input v-model="keyword" placeholder="请输入体检任务、体检对象、等级、状态等关键词" clearable />
        <div>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </div>
      </div>
      <el-table :data="visibleRows" stripe border>
        <el-table-column prop="name" label="体检任务" min-width="230" />
        <el-table-column prop="objectName" label="体检对象" min-width="170" />
        <el-table-column prop="qualityGrade" label="数据质量" width="100">
          <template #default="{ row }"><el-tag type="success">{{ row.qualityGrade }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="score" label="评分" width="90" />
        <el-table-column prop="grade" label="等级" width="90">
          <template #default="{ row }"><el-tag :type="row.grade === 'D' ? 'danger' : row.grade === 'C' ? 'warning' : 'success'">{{ row.grade }}</el-tag></template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }"><el-tag :type="isCompleted(row) ? 'success' : 'warning'">{{ resultStatus(row) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="130">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="!isCompleted(row)" @click="viewReport(row)">
              查看报告
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import MetricCard from '@/components/MetricCard.vue'
import { api } from '@/services/api'

const rows = ref<any[]>([])
const reports = ref<any[]>([])
const activeTask = ref<any>()
const resultDetail = ref<any>({})
const keyword = ref('')
const route = useRoute()
const router = useRouter()

const load = async () => {
  const [taskRows, reportRows] = await Promise.all([api.getCheckTasks(), api.getReports()])
  rows.value = taskRows
  reports.value = reportRows
  const taskId = Number(route.query.taskId || 0)
  activeTask.value = rows.value.find((row) => Number(row.id) === taskId) || rows.value[0]
  if (activeTask.value?.id) await loadResult(Number(activeTask.value.id))
}

onMounted(load)

const avgScore = computed(() => Math.round(rows.value.reduce((sum, row) => sum + Number(row.score || 0), 0) / Math.max(rows.value.length, 1)))
const filteredRows = computed(() =>
  rows.value.filter((row) => {
      const keywordText = keyword.value.trim().toLowerCase()
      if (keywordText) {
        const objectTypeText = row.objectType === 'building' ? '建筑' : row.objectType === 'enterprise' ? '企业' : row.objectType
      const searchText = `${row.name || ''}${row.objectName || ''}${row.objectType || ''}${objectTypeText || ''}${row.qualityGrade || ''}${row.score || ''}${row.grade || ''}${resultStatus(row)}`.toLowerCase()
      if (!searchText.includes(keywordText)) return false
    }
    return true
  })
)
const visibleRows = computed(() => filteredRows.value.slice(0, 10))
const activeAlerts = computed(() => resultDetail.value?.alerts || [])
const activeSuggestions = computed(() => resultDetail.value?.suggestions || [])

const loadResult = async (id: number) => {
  resultDetail.value = await api.getCheckTaskResult(id)
}

const selectTask = async (row: any) => {
  activeTask.value = row
  await loadResult(Number(row.id))
}

const reportForTask = (row: any) =>
  reports.value.find((report) => Number(report.checkTaskId) === Number(row.id)) ||
  reports.value.find((report) => row.objectName && report.objectName === row.objectName)

const isCompleted = (row: any) => ['已完成', '已生成报告', 'completed', 'reported'].includes(String(row.status || ''))

const resultStatus = (row: any) => (isCompleted(row) ? '已完成' : '未完成')

const reportTab = (row: any) => (row.objectType === 'enterprise' ? 'enterprise' : 'building')

const goReportPage = (row: any, report?: any) => {
  router.push({
    path: '/report-analysis/reports',
    query: {
      tab: reportTab(row),
      ...(report?.id ? { reportId: String(report.id) } : {}),
      ...(row.objectName ? { objectName: row.objectName } : {})
    }
  })
}

const viewReport = async (row: any) => {
  if (!isCompleted(row)) return
  await selectTask(row)
  let report = reportForTask(row)
  if (report) {
    goReportPage(row, report)
    return
  }
  report = await api.generateTaskReport(row.id)
  await load()
  goReportPage(row, report)
}

const handleSearch = () => {
  ElMessage.success(`已筛选出 ${filteredRows.value.length} 条结果`)
}

const resetFilters = () => {
  keyword.value = ''
}
</script>

<style scoped>
.page-actions {
  display: flex;
  gap: 10px;
}

.result-table-head {
  align-items: flex-start;
}

.result-filter {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
  padding: 14px 0 16px;
  border-top: 1px solid #edf1f7;
}

.result-filter :deep(.el-input) {
  flex: 1 1 420px;
  max-width: 620px;
}

.result-filter > div {
  flex: 0 0 auto;
  display: flex;
  gap: 10px;
}

@media (max-width: 720px) {
  .result-filter :deep(.el-input),
  .result-filter > div {
    width: 100%;
    max-width: none;
  }
}
</style>
