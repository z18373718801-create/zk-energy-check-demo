<template>
  <div class="page import-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">数据导入</h1>
        <div class="page-subtitle">支持客户、建筑、企业、设备、测点和能耗数据模板导入</div>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard label="导入批次" :value="records.length" unit="次" trend="实时统计" icon="Upload" color="#0b64d8" />
      <MetricCard label="成功记录" :value="successRows" unit="条" trend="实时统计" icon="CircleCheck" color="#20b486" />
      <MetricCard label="异常记录" :value="failedRows" unit="条" trend="动态计算" icon="Warning" color="#f59e0b" />
      <MetricCard label="成功率" :value="successRate" unit="%" trend="实时统计" icon="PieChart" color="#7c3aed" />
    </div>

    <div class="import-layout">
      <div class="panel panel-body">
        <div class="section-head">
          <h3 class="panel-title">导入模板</h3>
        </div>
        <div class="template-grid">
          <div v-for="item in templates" :key="item.name" class="template-card">
            <div class="template-icon" :style="{ color: item.color, background: `${item.color}18` }">
              <el-icon><component :is="item.icon" /></el-icon>
            </div>
            <strong>{{ item.name }}</strong>
            <span>{{ item.desc }}</span>
            <el-button size="small" plain @click="downloadTemplate(item.type)">下载模板</el-button>
          </div>
        </div>
      </div>

      <div class="panel panel-body upload-panel">
        <div class="section-head">
          <h3 class="panel-title">上传导入</h3>
          <el-button type="primary" :icon="Upload" :loading="uploading" @click="submitUpload">上传导入</el-button>
        </div>
        <el-upload drag action="#" :auto-upload="false" :limit="1" :on-change="handleFileChange" :on-remove="handleFileRemove">
          <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
          <div class="el-upload__text">拖拽 Excel/CSV 到此处，或 <em>点击选择文件</em></div>
          <template #tip>
            <div class="el-upload__tip">支持 .xlsx / .csv，选择文件后点击右上角“上传导入”。</div>
          </template>
        </el-upload>
        <el-alert v-if="selectedFileName" :title="`已选择：${selectedFileName}`" type="success" :closable="false" />
      </div>
    </div>

    <div class="two-one-grid">
      <div class="panel panel-body table-card">
        <div class="section-head import-record-head">
          <div>
            <h3 class="panel-title">导入记录</h3>
            <div class="panel-subtitle">共 {{ filteredRecords.length }} 条记录</div>
          </div>
          <div class="record-actions">
            <el-radio-group v-model="dataType" size="small">
              <el-radio-button v-for="item in typeOptions" :key="item" :label="item" />
            </el-radio-group>
            <el-button :icon="Upload" @click="load">刷新记录</el-button>
            <el-button plain type="primary" :icon="Download" @click="api.exportImportRecords">导出记录</el-button>
          </div>
        </div>
        <div class="import-filter record-filter">
          <el-input v-model="keyword" placeholder="请输入导入批次、文件名、对象名称等关键词" clearable />
          <div>
            <el-button type="primary" @click="handleSearch">查询</el-button>
            <el-button @click="resetFilters">重置</el-button>
          </div>
        </div>
        <el-table :data="visibleRecords" stripe border>
          <el-table-column prop="batchNo" label="导入批次" width="150" />
          <el-table-column prop="name" label="导入文件" min-width="230" />
          <el-table-column prop="type" label="类型" width="130" />
          <el-table-column prop="objectName" label="导入对象" width="150" />
          <el-table-column prop="rows" label="数据行数" width="110" />
          <el-table-column prop="success" label="成功行数" width="110" />
          <el-table-column prop="failed" label="异常行数" width="110" />
          <el-table-column prop="time" label="导入时间" width="170" />
          <el-table-column prop="status" label="状态" width="120">
            <template #default="{ row }"><el-tag :type="row.status === '导入成功' ? 'success' : 'warning'">{{ row.status }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="130">
            <template #default="{ row }">
              <el-button link type="primary" @click="loadErrors(row)">查看</el-button>
              <el-button link type="primary" @click="runQuality(row)">质检</el-button>
              <el-button link type="primary" @click="loadErrors(row)">错误</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="panel panel-body quality-result">
        <h3 class="panel-title">质量结果</h3>
        <BaseChart title="导入质量分布" :height="220" :option="qualityOption" />
        <div class="quality-summary">
          <div><span>测点匹配率</span><strong>{{ pointMatchRate }}%</strong></div>
          <div><span>异常记录</span><strong>{{ failedRows }} 条</strong></div>
          <div><span>待质检批次</span><strong>{{ pendingCount }} 批</strong></div>
          <div><span>建议处理</span><strong>补录/核查</strong></div>
        </div>
        <div v-if="errorRows.length" class="error-list">
          <h4>错误明细</h4>
          <div v-for="item in visibleErrorRows" :key="item.id || item.rowNo" class="error-item">
            <strong>第 {{ item.rowNo }} 行</strong>
            <span>{{ item.fieldName || '-' }}：{{ item.message || item.errorMessage }}</span>
          </div>
        </div>
      </div>
    </div>

    <div class="embedded-quality">
      <DataQuality />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Download, Upload, UploadFilled } from '@element-plus/icons-vue'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import DataQuality from './DataQuality.vue'
import { api } from '@/services/api'

const dataType = ref('能耗数据')
const keyword = ref('')
const typeOptions = ['客户档案', '建筑档案', '企业档案', '设备台账', '测点配置', '能耗数据']
const importTypeMap: Record<string, string> = {
  客户档案: 'customer',
  建筑档案: 'building',
  企业档案: 'enterprise',
  设备台账: 'device',
  测点配置: 'measure_point',
  能耗数据: 'energy_data'
}

const templates = [
  { name: '客户导入模板', desc: '批量导入客户档案', icon: 'User', color: '#0b64d8', type: 'customer' },
  { name: '建筑导入模板', desc: '批量导入建筑基础信息', icon: 'OfficeBuilding', color: '#20b486', type: 'building' },
  { name: '企业导入模板', desc: '批量导入企业能碳信息', icon: 'HomeFilled', color: '#f59e0b', type: 'enterprise' },
  { name: '设备导入模板', desc: '批量导入设备台账', icon: 'Monitor', color: '#7c3aed', type: 'device' },
  { name: '测点导入模板', desc: '批量导入测点配置', icon: 'Aim', color: '#0ea5e9', type: 'measure_point' },
  { name: '能耗数据模板', desc: '导入小时、日、月能耗', icon: 'DataLine', color: '#ef4444', type: 'energy_data' }
]

const records = ref<any[]>([])
const selectedFile = ref<File | null>(null)
const selectedFileName = ref('')
const uploading = ref(false)
const errorRows = ref<any[]>([])

const load = async () => {
  const recordData = await api.getImportRecords()
  records.value = recordData
}

onMounted(load)

const totalRows = computed(() => records.value.reduce((sum, row) => sum + Number(row.rows || 0), 0))
const successRows = computed(() => records.value.reduce((sum, row) => sum + Number(row.success || 0), 0))
const failedRows = computed(() => records.value.reduce((sum, row) => sum + Number(row.failed || 0), 0))
const pendingCount = computed(() => records.value.filter((row) => row.status === '待质检').length)
const successRate = computed(() => (totalRows.value ? ((successRows.value / totalRows.value) * 100).toFixed(1) : '0.0'))
const pointMatchRate = computed(() => (totalRows.value ? Math.max(0, 100 - (failedRows.value / totalRows.value) * 100).toFixed(1) : '100.0'))
const filteredRecords = computed(() =>
  records.value.filter((row) => {
    const searchText = `${row.batchNo || ''}${row.name || ''}${row.type || ''}${row.objectName || ''}${row.status || ''}`.toLowerCase()
    const keywordText = keyword.value.trim().toLowerCase()
    if (keywordText && !searchText.includes(keywordText)) return false
    if (dataType.value && row.type !== dataType.value) return false
    return true
  })
)
const visibleRecords = computed(() => filteredRecords.value.slice(0, 10))
const visibleErrorRows = computed(() => errorRows.value.slice(0, 8))

const qualityOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { bottom: 0 },
  series: [{ type: 'pie', radius: ['45%', '70%'], label: { show: false }, labelLine: { show: false }, data: [{ name: '成功', value: successRows.value }, { name: '待质检', value: pendingCount.value }, { name: '失败', value: failedRows.value }] }]
}))

const handleFileChange = (file: any) => {
  selectedFile.value = file.raw
  selectedFileName.value = file.name
}

const handleFileRemove = () => {
  selectedFile.value = null
  selectedFileName.value = ''
}

const submitUpload = async () => {
  if (!selectedFile.value) {
    ElMessage.warning('请先选择 Excel 或 CSV 文件')
    return
  }
  uploading.value = true
  try {
    const result: any = await api.uploadImport({
      file: selectedFile.value,
      importType: importTypeMap[dataType.value] || 'energy_data'
    })
    records.value = await api.getImportRecords()
    if (result?.errors?.length) errorRows.value = result.errors
    const total = Number(result.totalRows ?? result.rows ?? 0)
    const success = Number(result.successRows ?? result.success ?? 0)
    const failed = Number(result.failedRows ?? result.failed ?? 0)
    if (total === 0) {
      ElMessage.warning('文件已上传，但未解析到数据行，请检查文件是否为空或表头是否正确')
    } else {
      ElMessage.success(`导入完成：成功 ${success} 行，失败 ${failed} 行`)
    }
  } catch (error: any) {
    const message = String(error?.message || error || '上传失败')
    ElMessage.error(`上传失败：${message.slice(0, 120)}`)
  } finally {
    uploading.value = false
  }
}

const runQuality = async (row: any) => {
  const result: any = await api.runQualityCheck(row.id)
  records.value = await api.getImportRecords()
  ElMessage.success(`质检完成：${result.score} 分，${result.grade} 级，发现 ${result.issueCount || 0} 个问题`)
}

const loadErrors = async (row: any) => {
  errorRows.value = await api.getImportErrors(row.id)
  if (!errorRows.value.length) ElMessage.info('该批次暂无错误明细')
}

const handleSearch = () => {
  ElMessage.success(`已筛选出 ${filteredRecords.value.length} 条导入记录`)
}

const resetFilters = () => {
  keyword.value = ''
}

const downloadTemplate = async (type: string) => {
  await api.downloadImportTemplate(type)
  ElMessage.success('模板已下载')
}

</script>

<style scoped>
.import-filter {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

.import-record-head {
  align-items: flex-start;
  gap: 16px;
}

.record-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  justify-content: flex-end;
}

.record-filter {
  padding: 14px 0 16px;
  border-top: 1px solid #edf1f7;
}

.import-filter :deep(.el-input),
.import-filter :deep(.el-select) {
  flex: 1 1 220px;
  min-width: 180px;
  max-width: 360px;
}

.import-filter :deep(.el-date-editor) {
  flex: 1 1 360px;
  min-width: 280px;
  max-width: 560px;
}

.record-filter :deep(.el-input) {
  flex: 1 1 420px;
  max-width: 620px;
}

.import-filter > div:last-child {
  flex: 0 0 auto;
  display: flex;
  gap: 10px;
}

.import-layout {
  display: grid;
  grid-template-columns: 1.25fr 0.75fr;
  gap: 16px;
}

.template-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.template-card {
  display: grid;
  gap: 9px;
  padding: 16px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
}

.template-icon {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  font-size: 22px;
}

.template-card span,
.quality-summary span {
  color: var(--zk-muted);
  font-size: 13px;
}

.upload-panel {
  display: grid;
  align-content: start;
  gap: 16px;
}

.quality-summary {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
}

.quality-summary div {
  display: grid;
  gap: 5px;
  padding: 12px;
  border-radius: 8px;
  background: #f7fbff;
}

.quality-summary strong {
  color: #17325f;
}

.error-list {
  display: grid;
  gap: 8px;
  margin-top: 14px;
}

.error-list h4 {
  margin: 0;
  color: #17325f;
}

.error-item {
  display: grid;
  gap: 4px;
  padding: 10px;
  border-radius: 8px;
  background: #fff7ed;
  color: #7c2d12;
}

.embedded-quality {
  margin-top: 16px;
}

.embedded-quality :deep(.page-header) {
  display: none;
}

.embedded-quality :deep(.quality-page) {
  display: grid;
  gap: 16px;
}

@media (max-width: 1200px) {
  .import-layout,
  .template-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 1400px) {
  .import-page :deep(.two-one-grid) {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 720px) {
  .import-layout,
  .template-grid {
    grid-template-columns: 1fr;
  }

  .import-filter :deep(.el-input),
  .import-filter :deep(.el-select),
  .import-filter :deep(.el-date-editor),
  .import-filter > div:last-child {
    width: 100%;
    max-width: none;
  }

  .record-actions,
  .record-actions :deep(.el-radio-group) {
    width: 100%;
  }
}
</style>
