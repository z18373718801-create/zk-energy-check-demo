<template>
  <div class="page module-list-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ title }}</h1>
        <div class="page-subtitle">{{ subtitle }}</div>
      </div>
      <div class="page-actions">
        <el-button :icon="Download">导出</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">{{ addText }}</el-button>
      </div>
    </div>

    <div class="panel panel-body">
      <div class="module-filter">
        <template v-for="filter in normalizedFilters" :key="filter.key">
          <el-input v-if="filter.type === 'input'" v-model="filterValues[filter.key]" :placeholder="filter.placeholder" clearable :suffix-icon="Search" />
          <el-select v-else-if="filter.type === 'select'" v-model="filterValues[filter.key]" :placeholder="filter.placeholder" clearable>
            <el-option v-for="option in filter.options" :key="option" :label="option" :value="option" />
          </el-select>
          <el-date-picker v-else v-model="filterValues[filter.key]" type="daterange" start-placeholder="开始日期" end-placeholder="结束日期" />
        </template>
        <div class="filter-buttons">
          <el-button type="primary" :icon="Search">查询</el-button>
          <el-button>重置</el-button>
          <el-button v-if="secondaryAction" plain type="primary">{{ secondaryAction }}</el-button>
        </div>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard v-for="metric in metrics" :key="metric.label" v-bind="metric" />
    </div>

    <div class="module-visual-grid">
      <div class="panel panel-body module-overview">
        <div class="section-head">
          <div>
            <h3 class="panel-title">{{ overviewTitle }}</h3>
            <div class="panel-subtitle">按当前模块数据自动汇总关键状态</div>
          </div>
        </div>
        <div class="overview-bars">
          <div v-for="item in overviewItems" :key="item.label" class="overview-bar">
            <div>
              <span>{{ item.label }}</span>
              <strong>{{ item.value }}</strong>
            </div>
            <el-progress :percentage="item.percent" :show-text="false" />
          </div>
        </div>
      </div>

      <BaseChart v-if="showChart" :title="chartTitle" :height="220" :option="chartOption" />

      <div class="panel panel-body distribution-card">
        <div class="section-head">
          <h3 class="panel-title">{{ distributionTitle }}</h3>
        </div>
        <div class="distribution-list">
          <div v-for="item in distributionItems" :key="item.name">
            <span>
              <i :style="{ background: item.color || '#0b64d8' }"></i>
              {{ item.name }}
            </span>
            <strong>{{ item.value }}</strong>
          </div>
        </div>
      </div>
    </div>

    <div class="panel panel-body table-card">
      <div class="section-head">
        <div>
          <h3 class="panel-title">{{ tableTitle }}</h3>
          <div class="panel-subtitle">共 {{ rows.length }} 条记录</div>
        </div>
        <el-button plain type="primary">{{ batchAction }}</el-button>
      </div>
      <el-table :data="pagedRows" stripe border>
        <el-table-column v-for="column in columns" :key="column.prop" :prop="column.prop" :label="column.label" :min-width="column.width || 120">
          <template #default="{ row }">
            <el-tag v-if="column.tag" :type="tagType(cellValue(row, column.prop))">{{ formatValue(cellValue(row, column.prop)) }}</el-tag>
            <span v-else>{{ formatValue(cellValue(row, column.prop)) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="190">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row, true)">查看</el-button>
            <el-button link type="primary" @click="openDetail(row)">编辑</el-button>
            <el-button link type="danger" @click="removeRow(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination">
        <el-pagination v-model:current-page="currentPage" v-model:page-size="pageSize" background layout="total, sizes, prev, pager, next" :page-sizes="[10, 20, 50]" :total="rows.length" />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="640px">
      <el-form label-width="120px">
        <el-form-item v-for="column in columns.slice(0, 7)" :key="column.prop" :label="column.label">
          <el-input v-model="formData[column.prop]" :disabled="readonly" placeholder="请输入" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button v-if="!readonly" type="primary" :loading="saving" @click="saveRow">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import { api } from '@/services/api'

type Column = { prop: string; label: string; width?: number; tag?: boolean }
type Filter = { key: string; type: 'input' | 'select' | 'date'; placeholder: string; options?: string[] }
type Distribution = { name: string; value: number | string; color?: string }

const props = withDefaults(
  defineProps<{
    title: string
    subtitle: string
    rows: Record<string, any>[]
    columns: Column[]
    metrics: { label: string; value: string | number; unit?: string; trend?: string; icon?: string; color?: string }[]
    filters?: Filter[]
    overviewKey?: string
    overviewTitle?: string
    chartTitle?: string
    chartKey?: string
    distributionTitle?: string
    distributionItems?: Distribution[]
    tableTitle?: string
    addText?: string
    secondaryAction?: string
    batchAction?: string
    resource?: string
  }>(),
  {
    overviewTitle: '模块概览',
    chartTitle: '类型分布',
    distributionTitle: '业务摘要',
    tableTitle: '数据明细',
    addText: '新增',
    secondaryAction: '',
    batchAction: '批量操作'
  }
)

const emit = defineEmits<{ refresh: [] }>()

const dialogVisible = ref(false)
const activeRow = ref<Record<string, any>>()
const formData = ref<Record<string, any>>({})
const readonly = ref(false)
const saving = ref(false)
const currentPage = ref(1)
const pageSize = ref(10)
const filterValues = reactive<Record<string, string>>({})

const pagedRows = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value
  return props.rows.slice(start, start + pageSize.value)
})

const normalizedFilters = computed<Filter[]>(
  () =>
    props.filters || [
      { key: 'keyword', type: 'input', placeholder: `请输入${props.title}关键词` },
      { key: 'status', type: 'select', placeholder: '状态/类型', options: ['启用', '在线', '离线', '待处理', '已完成'] },
      { key: 'owner', type: 'select', placeholder: '所属对象', options: ['振坤科技有限公司', '宁波某职业学校', '某工业园区'] },
      { key: 'date', type: 'date', placeholder: '日期' }
    ]
)

const dialogTitle = computed(() => {
  if (readonly.value) return `${props.title}详情`
  return activeRow.value?.id ? `编辑${props.title}` : `新增${props.title}`
})

const openCreate = () => {
  activeRow.value = undefined
  formData.value = {}
  readonly.value = false
  dialogVisible.value = true
}

const openDetail = (row: Record<string, any>, viewOnly = false) => {
  activeRow.value = row
  formData.value = { ...row }
  readonly.value = viewOnly
  dialogVisible.value = true
}

const editablePayload = () => {
  const payload: Record<string, any> = {}
  props.columns.slice(0, 7).forEach((column) => {
    const value = formData.value[column.prop]
    if (value !== undefined && value !== null && value !== '') payload[column.prop] = value
  })
  return payload
}

const saveRow = async () => {
  if (!props.resource) {
    ElMessage.warning('当前页面未配置保存接口')
    return
  }
  saving.value = true
  try {
    const payload = editablePayload()
    if (activeRow.value?.id) await api.updateResource(props.resource, activeRow.value.id, payload)
    else await api.createResource(props.resource, payload)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    emit('refresh')
  } finally {
    saving.value = false
  }
}

const removeRow = async (row: Record<string, any>) => {
  if (!props.resource || !row.id) {
    ElMessage.warning('当前页面未配置删除接口')
    return
  }
  await ElMessageBox.confirm('确认删除这条记录吗？删除后会在数据库中标记为已删除。', '删除确认', { type: 'warning' })
  await api.deleteResource(props.resource, row.id)
  ElMessage.success('删除成功')
  emit('refresh')
}

const overviewItems = computed(() => {
  const key = props.overviewKey || props.columns.find((column) => ['status', 'stage', 'grade', 'type', 'role', 'category', 'energyType'].includes(column.prop))?.prop
  const total = Math.max(props.rows.length, 1)
  if (!key) return [{ label: '记录数', value: props.rows.length, percent: 100 }]
  const counts = props.rows.reduce<Record<string, number>>((acc, row) => {
    const value = formatValue(row[key]) || '其他'
    acc[value] = (acc[value] || 0) + 1
    return acc
  }, {})
  return Object.entries(counts)
    .slice(0, 5)
    .map(([label, value]) => ({ label, value, percent: Math.round((value / total) * 100) }))
})

const chartData = computed(() => {
  const key = props.chartKey || props.overviewKey
  if (!key) return overviewItems.value.map((item) => ({ name: item.label, value: item.value }))
  const counts = props.rows.reduce<Record<string, number>>((acc, row) => {
    const value = formatValue(row[key]) || '其他'
    acc[value] = (acc[value] || 0) + 1
    return acc
  }, {})
  return Object.entries(counts).map(([name, value]) => ({ name, value }))
})

const showChart = computed(() => chartData.value.length > 0)
const chartOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 8, top: 'center', orient: 'vertical' },
  series: [{ type: 'pie', radius: ['42%', '70%'], center: ['35%', '50%'], label: { show: false }, labelLine: { show: false }, data: chartData.value }]
}))

const distributionItems = computed<Distribution[]>(() => {
  if (props.distributionItems?.length) return props.distributionItems
  return overviewItems.value.map((item, index) => ({
    name: item.label,
    value: item.value,
    color: ['#0b64d8', '#20b486', '#f59e0b', '#7c3aed', '#ef4444'][index % 5]
  }))
})

const fieldFallbacks: Record<string, string[]> = {
  type: ['type', 'typeCode', 'customerType', 'buildingType', 'projectTypeCode', 'alertTypeCode'],
  industry: ['industry', 'industryCode'],
  contact: ['contact', 'contactName'],
  phone: ['phone', 'contactPhone'],
  stage: ['stage', 'serviceStageCode'],
  mode: ['mode', 'cooperationModeCode', 'serviceModeCode'],
  users: ['users', 'userCount'],
  employees: ['employees', 'employeeCount'],
  acType: ['acType', 'acTypeCode'],
  lightingType: ['lightingType', 'lightingTypeCode'],
  metering: ['metering', 'hasSubMetering'],
  waterMeter: ['waterMeter', 'hasWaterMeter'],
  communication: ['communication', 'communicationCode'],
  status: ['status', 'statusCode', 'onlineStatusCode'],
  category: ['category', 'categoryCode'],
  logic: ['logic', 'logicText'],
  threshold: ['threshold', 'thresholdValue'],
  enabled: ['enabled', 'statusCode'],
  objectName: ['objectName', 'object_name'],
  qualityGrade: ['qualityGrade', 'qualityGradeCode'],
  grade: ['grade', 'gradeCode'],
  energy: ['energy', 'energyTypeCode'],
  factor: ['factor', 'factorValue'],
  unit: ['unit', 'factorUnit'],
  region: ['region', 'regionCode']
}

const valueMaps: Record<string, string> = {
  school: '学校',
  hospital: '医院',
  park: '园区',
  enterprise: '企业',
  first_visit: '初访',
  checking: '体检',
  proposal: '方案',
  check: '体检',
  retrofit: '改造',
  school_teaching: '学校教学楼',
  public: '公共建筑',
  office: '办公',
  machinery: '机械制造',
  electronics: '电子',
  food: '食品',
  electric_meter: '智能电表',
  water_meter: '智能水表',
  gas_meter: '气表',
  ac_loop: '空调回路',
  lighting_loop: '照明回路',
  air_compressor: '空压机',
  pump: '水泵',
  gateway: '网关设备',
  environment_sensor: '环境传感器',
  excel: 'Excel',
  api: 'API',
  mqtt: 'MQTT',
  online: '在线',
  offline: '离线',
  unknown: '未知',
  numeric: '数值',
  status: '状态',
  electricity: '用电',
  water: '用水',
  building: '建筑',
  normal: '一般',
  medium: '中',
  high: '高',
  low: '低',
  enabled: '启用',
  disabled: '停用',
  split: '分体空调',
  vrf: '多联机',
  central: '中央空调',
  smart: '智能照明',
  mixed: '混合',
  pending: '待处理',
  completed: '已完成',
  reported: '已生成报告',
  ready: '可下载',
  reviewing: '待复核'
}

const cellValue = (row: Record<string, any>, prop: string) => {
  const keys = fieldFallbacks[prop] || [prop]
  let value = keys.map((key) => row[key]).find((item) => item !== undefined && item !== null && item !== '')
  if (prop === 'region' && !value) {
    value = [row.regionProvince, row.regionCity, row.regionDistrict].filter(Boolean).join('')
  }
  if (prop === 'threshold' && !value && row.thresholdValue !== undefined) {
    value = `${row.thresholdValue}${row.thresholdUnit || ''}`
  }
  return value
}

const formatValue = (value: unknown) => {
  if (Array.isArray(value)) return value.join('、')
  if (typeof value === 'boolean') return value ? '是' : '否'
  if (value === 1) return '是'
  if (value === 0) return '否'
  const raw = value == null || value === '' ? '--' : String(value)
  return valueMaps[raw] || raw
}

const tagType = (value: unknown) => {
  if (['在线', '启用', '已完成', '可下载', 'A', 'B', '优', '良好', '高'].includes(String(value))) return 'success'
  if (['离线', '严重', 'D', 'E', '禁用'].includes(String(value))) return 'danger'
  if (['待复核', '未处理', '中等', 'C', '处理中', '待沟通'].includes(String(value))) return 'warning'
  return 'info'
}
</script>

<style scoped>
.page-actions,
.filter-buttons {
  display: flex;
  gap: 10px;
}

.module-filter {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

.module-filter :deep(.el-input),
.module-filter :deep(.el-select) {
  flex: 1 1 220px;
  min-width: 180px;
  max-width: 360px;
}

.module-filter :deep(.el-date-editor) {
  flex: 1 1 360px;
  min-width: 280px;
  max-width: 560px;
}

.filter-buttons {
  flex: 0 0 auto;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.module-visual-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(320px, 0.8fr) minmax(260px, 0.55fr);
  gap: 16px;
}

.module-overview,
.distribution-card {
  min-height: 254px;
}

.overview-bars {
  display: grid;
  gap: 14px;
}

.overview-bar {
  display: grid;
  gap: 8px;
}

.overview-bar div,
.distribution-list div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.overview-bar span,
.distribution-list span {
  color: #445670;
  font-size: 13px;
}

.overview-bar strong,
.distribution-list strong {
  color: #17325f;
}

.distribution-list {
  display: grid;
  gap: 13px;
}

.distribution-list i {
  width: 8px;
  height: 8px;
  display: inline-block;
  margin-right: 7px;
  border-radius: 50%;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

@media (max-width: 1280px) {
  .module-visual-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .module-visual-grid {
    grid-template-columns: 1fr;
  }

  .module-filter :deep(.el-input),
  .module-filter :deep(.el-select),
  .module-filter :deep(.el-date-editor),
  .filter-buttons {
    width: 100%;
    max-width: none;
  }
}
</style>
