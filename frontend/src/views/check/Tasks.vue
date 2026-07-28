<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">体检任务</h1>
        <div class="page-subtitle">创建体检任务，选择对象和周期，运行规则诊断并生成结果</div>
      </div>
      <el-button type="primary" :icon="Plus" @click="dialogVisible = true">新建体检任务</el-button>
    </div>

    <div class="metric-grid">
      <MetricCard v-for="metric in taskMetrics" :key="metric.label" v-bind="metric" />
    </div>

    <div class="two-one-grid">
      <div class="panel panel-body check-flow-panel">
        <h3 class="panel-title">体检流程</h3>
        <el-steps :active="4" finish-status="success" align-center>
          <el-step title="对象建档" description="客户/建筑/企业" />
          <el-step title="数据接入" description="设备/测点/导入" />
          <el-step title="质量检查" description="缺失/异常/单位" />
          <el-step title="综合诊断" description="规则诊断与评分" />
          <el-step title="报告建议" description="报告与节能项目" />
        </el-steps>
      </div>
      <BaseChart title="任务评分等级分布" :height="190" :option="gradeOption" />
    </div>

    <div class="panel panel-body table-card">
      <div class="section-head task-table-head">
        <div>
          <h3 class="panel-title">体检任务列表</h3>
          <div class="panel-subtitle">共 {{ filteredRows.length }} 条记录</div>
        </div>
      </div>
      <div class="task-filter">
        <el-input v-model="keyword" placeholder="请输入任务名称、体检对象、对象类型、状态等关键词" clearable />
        <el-segmented v-model="statusFilter" :options="statusOptions" />
        <div>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </div>
      </div>
      <el-table :data="visibleRows" stripe border>
        <el-table-column prop="name" label="任务名称" min-width="230" />
        <el-table-column prop="objectName" label="体检对象" min-width="170" />
        <el-table-column prop="objectType" label="对象类型" width="100">
          <template #default="{ row }"><el-tag>{{ row.objectType === 'building' ? '建筑' : '企业' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="startDate" label="开始日期" width="120" />
        <el-table-column prop="endDate" label="结束日期" width="120" />
        <el-table-column prop="score" label="评分" width="90" />
        <el-table-column prop="grade" label="等级" width="90">
          <template #default="{ row }"><el-tag :type="row.grade === 'D' ? 'danger' : row.grade === 'C' ? 'warning' : 'success'">{{ row.grade }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="120">
          <template #default="{ row }"><el-tag :type="row.status === '已完成' ? 'success' : 'warning'">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="210">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button link type="primary" :loading="runningId === row.id" @click="run(row.id)">运行诊断</el-button>
              <el-button link type="primary" @click="viewResult(row)">查看结果</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <div class="table-pagination">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          background
          layout="total, sizes, prev, pager, next, jumper"
          :page-sizes="[10, 20, 50]"
          :total="filteredRows.length"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" title="新建体检任务" width="620px">
      <el-form label-width="110px">
        <el-form-item label="任务名称"><el-input v-model="taskForm.name" placeholder="请输入任务名称" /></el-form-item>
        <el-form-item label="对象类型">
          <el-radio-group v-model="taskForm.objectType">
            <el-radio-button label="building">建筑</el-radio-button>
            <el-radio-button label="enterprise">企业</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="体检对象">
          <el-select v-model="taskForm.objectName" filterable placeholder="请选择体检对象">
            <el-option v-for="item in objectOptions" :key="`${taskForm.objectType}-${item.id}`" :label="item.name" :value="item.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="体检周期"><el-date-picker v-model="taskForm.dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="dialogVisible = false">取消</el-button><el-button type="primary" @click="createTask">创建</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import { api } from '@/services/api'

const rows = ref<any[]>([])
const summary = ref<any>({})
const buildings = ref<any[]>([])
const enterprises = ref<any[]>([])
const keyword = ref('')
const statusFilter = ref('all')
const runningId = ref<number>()
const dialogVisible = ref(false)
const currentPage = ref(1)
const pageSize = ref(10)
const router = useRouter()
const statusOptions = [
  { label: '全部', value: 'all' },
  { label: '未完成', value: 'unfinished' },
  { label: '已完成', value: 'finished' }
]
const taskForm = ref({
  name: '',
  objectType: 'building',
  objectName: '',
  dateRange: ['2026-01-01', '2026-06-25'] as string[]
})

const load = async () => {
  const [rowData, summaryData] = await Promise.all([api.getCheckTasks(), api.getResourceSummary('check-tasks')])
  rows.value = rowData
  summary.value = summaryData
}

onMounted(async () => {
  await load()
  buildings.value = await api.getBuildings()
  enterprises.value = await api.getEnterprises()
  taskForm.value.objectName = buildings.value[0]?.name || ''
})

const taskMetrics = computed(() => summary.value.metrics || [])
const filteredRows = computed(() =>
  rows.value.filter((row) => {
    if (statusFilter.value === 'finished' && !isFinished(row.status)) return false
    if (statusFilter.value === 'unfinished' && isFinished(row.status)) return false
    const keywordText = keyword.value.trim().toLowerCase()
    if (keywordText) {
      const objectTypeText = row.objectType === 'building' ? '建筑' : row.objectType === 'enterprise' ? '企业' : row.objectType
      const searchText = `${row.name || ''}${row.objectName || ''}${row.objectType || ''}${objectTypeText || ''}${row.startDate || ''}${row.endDate || ''}${row.qualityGrade || ''}${row.score || ''}${row.grade || ''}${row.status || ''}`.toLowerCase()
      if (!searchText.includes(keywordText)) return false
    }
    return true
  })
)
const isFinished = (status: string) => ['已完成', '已生成报告'].includes(status)
const visibleRows = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value
  return filteredRows.value.slice(start, start + pageSize.value)
})
const objectOptions = computed(() => (taskForm.value.objectType === 'enterprise' ? enterprises.value : buildings.value))

const gradeOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 8, top: 'center', orient: 'vertical' },
  series: [{ type: 'pie', radius: ['45%', '72%'], center: ['36%', '50%'], label: { show: false }, labelLine: { show: false }, data: summary.value.distributionItems || [] }]
}))

const handleSearch = () => {
  currentPage.value = 1
  ElMessage.success(`已筛选出 ${filteredRows.value.length} 个任务`)
}

const resetFilters = () => {
  keyword.value = ''
  statusFilter.value = 'all'
  currentPage.value = 1
}

const run = async (id: number) => {
  runningId.value = id
  try {
    const result: any = await api.runCheckTask(id)
    await load()
    if (result?.autoReportStatus === 'failed') {
      ElMessage.warning(result.autoReportMessage || '诊断已完成，但自动生成报告失败')
    } else {
      ElMessage.success('规则诊断已完成，并已自动生成报告')
    }
  } finally {
    runningId.value = undefined
  }
}

const createTask = async () => {
  const [startDate, endDate] = taskForm.value.dateRange || ['2026-01-01', '2026-06-25']
  await api.createCheckTask({
    name: taskForm.value.name || `${taskForm.value.objectName}能效体检任务`,
    objectType: taskForm.value.objectType,
    objectName: taskForm.value.objectName,
    startDate,
    endDate
  })
  dialogVisible.value = false
  ElMessage.success('体检任务已创建')
  await load()
  currentPage.value = 1
}

const viewResult = (row: any) => {
  router.push({ path: '/report-analysis/results', query: { taskId: row.id } })
}

watch([keyword, statusFilter, pageSize], () => {
  currentPage.value = 1
})

watch(filteredRows, () => {
  const maxPage = Math.max(1, Math.ceil(filteredRows.value.length / pageSize.value))
  if (currentPage.value > maxPage) currentPage.value = maxPage
})
</script>

<style scoped>
.check-flow-panel {
  overflow-x: auto;
}

.check-flow-panel :deep(.el-steps) {
  min-width: 980px;
  padding-top: 8px;
}

.check-flow-panel :deep(.el-step__title),
.check-flow-panel :deep(.el-step__description) {
  white-space: nowrap;
  word-break: keep-all;
}

.check-flow-panel :deep(.el-step__description) {
  max-width: none;
}

.task-table-head {
  align-items: flex-start;
}

.task-filter {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
  padding: 14px 0 16px;
  border-top: 1px solid #edf1f7;
}

.task-filter :deep(.el-input) {
  flex: 1 1 420px;
  max-width: 620px;
}

.task-filter > div {
  flex: 0 0 auto;
  display: flex;
  gap: 10px;
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 14px;
  white-space: nowrap;
}

.row-actions :deep(.el-button) {
  margin-left: 0;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}

@media (max-width: 720px) {
  .task-filter :deep(.el-input),
  .task-filter > div {
    width: 100%;
    max-width: none;
  }
}
</style>
