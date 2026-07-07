<template>
  <div class="page quality-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">数据质量检查</h1>
        <div class="page-subtitle">对导入批次、测点匹配、缺失值、异常突增、单位一致性和重复数据进行质量评估</div>
      </div>
      <el-button type="primary" :icon="Document" :loading="checking" @click="runSelectedQuality">运行质检</el-button>
    </div>

    <div class="metric-grid">
      <MetricCard v-for="metric in qualityMetrics" :key="metric.label" v-bind="metric" />
    </div>

    <div class="two-one-grid">
      <div class="panel panel-body score-overview">
        <div>
          <h3 class="panel-title">质量评分概览</h3>
          <ScoreRing :score="avgScore" color="#0b64d8" />
        </div>
        <div class="quality-bars">
          <div v-for="item in scoreItems" :key="item.name" class="quality-bar">
            <span>{{ item.name }}</span>
            <el-progress :percentage="item.value" :show-text="false" />
            <strong>{{ item.value }} 分</strong>
          </div>
        </div>
      </div>
      <BaseChart title="问题类型分布" :height="260" :option="issuePieOption" />
    </div>

    <div class="panel panel-body table-card">
      <div class="section-head issue-head">
        <div>
          <h3 class="panel-title">问题明细列表</h3>
          <div class="panel-subtitle">共 {{ filteredIssues.length }} 条记录</div>
        </div>
        <div class="issue-actions">
          <el-button :icon="Download" @click="exportIssues">导出结果</el-button>
          <el-button type="primary" :icon="Document" @click="generateReport">生成检查报告</el-button>
        </div>
      </div>
      <div class="quality-filter issue-filter">
        <el-input v-model="batch" placeholder="请输入问题编号、数据批次、对象名称、测点编码等关键词" :suffix-icon="Search" clearable />
        <div class="filter-actions">
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </div>
      </div>
      <el-table :data="visibleIssueRows" stripe border>
        <el-table-column prop="code" label="问题编号" width="150" />
        <el-table-column prop="batch" label="数据批次" width="130" />
        <el-table-column prop="objectName" label="对象名称" min-width="160" />
        <el-table-column prop="pointCode" label="测点编码" width="130" />
        <el-table-column prop="type" label="问题类型" width="120" />
        <el-table-column prop="level" label="严重程度" width="100">
          <template #default="{ row }">
            <el-tag :type="row.level === '高' ? 'danger' : row.level === '中' ? 'warning' : 'success'">{{ row.level }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="time" label="发现时间" width="170" />
        <el-table-column prop="basis" label="判定依据" min-width="220" />
        <el-table-column prop="advice" label="处理建议" min-width="180" />
        <el-table-column prop="status" label="当前状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.status === '待处理' ? 'warning' : row.status === '已忽略' ? 'info' : 'success'">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="130">
          <template #default="{ row }">
            <el-button link type="primary" @click="viewIssue(row)">查看</el-button>
            <el-button link type="primary" @click="ignoreIssue(row)">忽略</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="filteredIssues.length" :page-size="10" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Document, Download, Search } from '@element-plus/icons-vue'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import ScoreRing from '@/components/ScoreRing.vue'
import { api } from '@/services/api'

const batch = ref('')
const checks = ref<any[]>([])
const issueRows = ref<any[]>([])
const importRecords = ref<any[]>([])
const selectedImportId = ref<number | ''>('')
const checking = ref(false)
const summary = ref<any>({})

const load = async () => {
  const [checkData, issueData, importData, summaryData] = await Promise.all([api.getQualityChecks(), api.getQualityIssues(), api.getImportRecords(), api.getDataQualitySummary()])
  checks.value = checkData
  issueRows.value = issueData
  importRecords.value = importData
  summary.value = summaryData
  selectedImportId.value = importData[0]?.id || ''
}

onMounted(load)

const qualityMetrics = computed(() => summary.value.metrics || [])
const avgScore = computed(() => Number(qualityMetrics.value.find((item: any) => item.label === '平均质量评分')?.value || 0))
const filteredIssues = computed(() =>
  issueRows.value.filter((row) => {
    const keyword = batch.value.trim()
    if (keyword) {
      const searchText = `${row.batch || ''}${row.code || ''}${row.objectName || ''}${row.pointCode || ''}${row.type || ''}${row.level || ''}${row.basis || ''}${row.advice || ''}${row.status || ''}`.toLowerCase()
      if (!searchText.includes(keyword.toLowerCase())) return false
    }
    return true
  })
)
const visibleIssueRows = computed(() => filteredIssues.value.slice(0, 10))

const scoreItems = computed(() => summary.value.scoreItems || [])

const issuePieOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 20, top: 'center', orient: 'vertical' },
  series: [
    {
      type: 'pie',
      radius: ['0%', '70%'],
      center: ['35%', '50%'],
      label: { show: false },
      labelLine: { show: false },
      data: [
        ...Object.entries(issueRows.value.reduce<Record<string, number>>((acc, row) => {
          acc[row.type] = (acc[row.type] || 0) + 1
          return acc
        }, {})).map(([name, value]) => ({ name, value }))
      ]
    }
  ]
}))

const runSelectedQuality = async () => {
  if (!selectedImportId.value) {
    ElMessage.warning('请选择需要质检的导入批次')
    return
  }
  checking.value = true
  try {
    const result: any = await api.runQualityCheck(Number(selectedImportId.value))
    await load()
    ElMessage.success(`质检完成：${result.score} 分，${result.grade} 级，发现 ${result.issueCount || 0} 个问题`)
  } finally {
    checking.value = false
  }
}

const handleSearch = () => {
  ElMessage.success(`已筛选出 ${filteredIssues.value.length} 条问题记录`)
}

const resetFilters = () => {
  batch.value = ''
}

const viewIssue = async (row: any) => {
  await ElMessageBox.alert(`判定依据：${row.basis || '--'}\n处理建议：${row.advice || '--'}`, row.code || '问题详情', {
    confirmButtonText: '知道了'
  })
}

const ignoreIssue = async (row: any) => {
  await api.updateQualityIssueStatus(row.id, 'ignored')
  ElMessage.success('问题已忽略')
  await load()
}

const exportIssues = async () => {
  await api.exportQualityIssues()
  ElMessage.success('质检问题已导出')
}

const generateReport = async () => {
  await api.generateQualityReport()
  ElMessage.success('检查报告已生成')
}
</script>

<style scoped>
.quality-filter {
  display: flex;
  flex-wrap: wrap;
  gap: 14px 16px;
  align-items: center;
}

.issue-head {
  align-items: flex-start;
  gap: 16px;
}

.issue-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  justify-content: flex-end;
}

.issue-filter {
  padding: 14px 0 16px;
  border-top: 1px solid #edf1f7;
}

.quality-filter :deep(.el-input),
.quality-filter :deep(.el-select) {
  flex: 1 1 220px;
  min-width: 180px;
  max-width: 360px;
}

.issue-filter :deep(.el-input) {
  flex: 1 1 420px;
  max-width: 620px;
}

.quality-filter :deep(.el-date-editor) {
  flex: 1 1 360px;
  min-width: 280px;
  max-width: 560px;
}

.period-switch,
.filter-actions {
  flex: 0 0 auto;
}

.filter-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10px;
  margin-left: auto;
}

.score-overview {
  display: grid;
  grid-template-columns: 210px 1fr;
  align-items: center;
  gap: 20px;
}

.score-overview > div:first-child {
  display: grid;
  justify-items: center;
  gap: 18px;
}

.quality-bars {
  display: grid;
  gap: 17px;
}

.quality-bar {
  display: grid;
  grid-template-columns: 68px 1fr 56px;
  align-items: center;
  gap: 14px;
  color: #33445f;
  font-size: 13px;
}

.quality-bar strong {
  color: #17325f;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

@media (max-width: 1100px) {
}

@media (max-width: 720px) {
  .score-overview {
    grid-template-columns: 1fr;
  }

  .quality-filter :deep(.el-input),
  .quality-filter :deep(.el-select),
  .quality-filter :deep(.el-date-editor),
  .period-switch,
  .filter-actions,
  .issue-actions {
    width: 100%;
    max-width: none;
  }
}
</style>
