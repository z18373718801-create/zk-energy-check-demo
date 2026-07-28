<template>
  <div class="page profile-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ title }}</h1>
      </div>
      <div class="profile-actions">
        <el-select v-model="selectedCustomer" placeholder="所属客户" @change="selectFirstMatching">
          <el-option v-for="customer in customerOptions" :key="customer" :label="customer" :value="customer" />
        </el-select>
        <el-select v-if="kind === 'all'" v-model="selectedObjectType" placeholder="对象类型" @change="selectFirstMatching">
          <el-option label="全部对象" value="all" />
          <el-option label="建筑" value="building" />
          <el-option label="企业" value="enterprise" />
        </el-select>
        <el-select v-model="selectedObject" placeholder="对象名称" @change="selectObject">
          <el-option v-for="item in objectOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-date-picker v-model="range" type="monthrange" start-placeholder="开始月份" end-placeholder="结束月份" />
        <el-button type="primary" :loading="loading" @click="loadTrend">查看画像</el-button>
      </div>
    </div>

    <div class="profile-hero">
      <div class="panel panel-body profile-basic">
        <h3 class="panel-title">基本信息</h3>
        <div class="object-info">
          <div class="object-photo">
            <div class="photo-building">
              <span></span><span></span><span></span>
            </div>
          </div>
          <div class="object-fields">
            <div v-for="item in baseInfo" :key="item.label">
              <span>{{ item.label }}</span>
              <strong>{{ item.value }}</strong>
            </div>
          </div>
        </div>
      </div>

      <div class="panel panel-body profile-score">
        <div class="score-main">
          <div>
            <h3 class="panel-title">能效评分</h3>
            <ScoreRing :score="object.score || 78" :color="gradeColor" />
            <span class="score-trend">较上期 ↑ 6.2</span>
          </div>
          <div class="grade-badge" :style="{ background: gradeColor }">
            <strong>{{ object.grade || 'B' }}</strong>
            <span>{{ object.grade === 'D' ? '较差' : object.grade === 'C' ? '一般' : '良好' }}</span>
            <small>处于同类对象前 28%</small>
          </div>
        </div>
        <div class="profile-metric-grid">
          <MetricCard v-for="metric in profileMetrics" :key="metric.label" v-bind="metric" />
        </div>
      </div>
    </div>

    <div class="chart-grid">
      <BaseChart :title="currentKind === 'building' ? '月度用电趋势' : '月度综合能耗趋势'" subtitle="单位：kWh" :height="240" :option="electricityOption" />
      <BaseChart title="月度用水趋势" subtitle="单位：m3" :height="240" :option="waterOption" />
      <BaseChart title="能源消费结构占比（按能耗）" :height="240" :option="energyStructureOption" />
      <BaseChart title="异常问题分布" :height="240" :option="alertOption" />
    </div>

    <div class="two-one-grid">
      <div class="panel panel-body conclusion-panel">
        <h3 class="panel-title">画像结论</h3>
        <div v-for="item in conclusions" :key="item.text" class="conclusion-row" :class="item.type">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.text }}</span>
        </div>
      </div>
      <div class="panel panel-body">
        <div class="section-head">
          <h3 class="panel-title">推荐节能项目</h3>
        </div>
        <SuggestionCards :items="suggestionCards" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import ScoreRing from '@/components/ScoreRing.vue'
import SuggestionCards from '@/components/SuggestionCards.vue'
import { api } from '@/services/api'

const props = defineProps<{ kind: 'building' | 'enterprise' | 'all'; title: string; subtitle: string }>()
const profiles = ref<any[]>([])
const object = ref<any>({})
const energy = ref<any[]>([])
const alerts = ref<any[]>([])
const selectedCustomer = ref('')
const selectedObjectType = ref<'all' | 'building' | 'enterprise'>(props.kind === 'all' ? 'all' : props.kind)
const selectedObject = ref('')
const range = ref<any>([new Date(2026, 0, 1), new Date()])
const loading = ref(false)

onMounted(async () => {
  const [buildingProfiles, enterpriseProfiles, buildings, enterprises, alertRows] = await Promise.all([
    props.kind === 'enterprise' ? Promise.resolve([]) : api.getBuildingProfiles(),
    props.kind === 'building' ? Promise.resolve([]) : api.getEnterpriseProfiles(),
    props.kind === 'enterprise' ? Promise.resolve([]) : api.getBuildings(),
    props.kind === 'building' ? Promise.resolve([]) : api.getEnterprises(),
    api.getAlerts()
  ])
  profiles.value = [
    ...mergeProfiles('building', buildingProfiles, buildings),
    ...mergeProfiles('enterprise', enterpriseProfiles, enterprises)
  ]
  object.value = preferredProfile(profiles.value) || {}
  selectedCustomer.value = object.value.customerName || ''
  selectedObjectType.value = props.kind === 'all' ? 'all' : currentKind.value
  selectedObject.value = objectKey(object.value)
  alerts.value = alertRows
  await loadTrend()
})

const objectTypeOf = (row: any) => (row?.objectType === 'enterprise' || row?.enterpriseId ? 'enterprise' : 'building')
const currentKind = computed<'building' | 'enterprise'>(() => objectTypeOf(object.value))
const objectId = (row: any) => Number(objectTypeOf(row) === 'building' ? row?.buildingId || row?.id : row?.enterpriseId || row?.id)
const objectKey = (row: any) => {
  const id = objectId(row)
  return id ? `${objectTypeOf(row)}:${id}` : ''
}

const mergeProfiles = (type: 'building' | 'enterprise', profileRows: any[], archiveRows: any[]) =>
  profileRows.map((profile: any) => {
    const id = Number(type === 'building' ? profile.buildingId || profile.id : profile.enterpriseId || profile.id)
    const archive: Record<string, any> = archiveRows.find((item: any) => Number(item.id) === id) || {}
    return mergeDefined(archive, profile, {
      objectType: type,
      name: profile.name || profile.objectName || archive.name,
      objectName: profile.objectName || profile.name || archive.name,
      customerName: profile.customerName || archive.customerName
    })
  })

const mergeDefined = (...rows: any[]): Record<string, any> =>
  rows.reduce<Record<string, any>>((acc, row) => {
    Object.entries(row || {}).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') acc[key] = value
    })
    return acc
  }, {})

const preferredProfile = (rows: any[]) => rows.find((row) => Number(row.area || 0) > 0 || Number(row.outputValue || 0) > 0 || row.type || row.industry) || rows[0]

const customerOptions = computed(() => {
  const names = profiles.value.map((item) => item.customerName).filter(Boolean)
  return [...new Set(names)]
})

const objectOptions = computed(() =>
  profiles.value
    .filter((item) => selectedObjectType.value === 'all' || objectTypeOf(item) === selectedObjectType.value)
    .filter((item) => !selectedCustomer.value || item.customerName === selectedCustomer.value)
    .map((item) => ({
      label: `${objectTypeOf(item) === 'building' ? '建筑' : '企业'}｜${item.objectName || item.name || objectId(item)}`,
      value: objectKey(item)
    }))
)

const selectObject = async () => {
  object.value = profiles.value.find((item) => objectKey(item) === selectedObject.value) || object.value
  selectedCustomer.value = object.value.customerName || selectedCustomer.value
  await loadTrend()
}

const selectFirstMatching = async () => {
  const next = profiles.value
    .filter((item) => selectedObjectType.value === 'all' || objectTypeOf(item) === selectedObjectType.value)
    .find((item) => !selectedCustomer.value || item.customerName === selectedCustomer.value)
  if (next) {
    object.value = next
    selectedObject.value = objectKey(next)
    await loadTrend()
  }
}

const loadTrend = async () => {
  const id = objectId(object.value)
  if (!id) return
  loading.value = true
  try {
    const params: Record<string, any> = {
      objectType: currentKind.value,
      granularity: 'month',
      startDate: formatDate(range.value?.[0] || new Date(2026, 0, 1)),
      endDate: formatEndDate(range.value?.[1] || new Date())
    }
    if (currentKind.value === 'building') params.buildingId = id
    else params.enterpriseId = id
    energy.value = await api.getAnalysisTrend(params)
  } finally {
    loading.value = false
  }
}

const gradeColor = computed(() => (object.value.grade === 'D' ? '#ef4444' : object.value.grade === 'C' ? '#f59e0b' : '#20b486'))
const formatDate = (value: Date) => `${value.getFullYear()}-${`${value.getMonth() + 1}`.padStart(2, '0')}-01`
const formatEndDate = (value: Date) => {
  const endOfMonth = new Date(value.getFullYear(), value.getMonth() + 1, 0)
  return `${endOfMonth.getFullYear()}-${`${endOfMonth.getMonth() + 1}`.padStart(2, '0')}-${`${endOfMonth.getDate()}`.padStart(2, '0')}`
}

const baseInfo = computed(() =>
  currentKind.value === 'building'
    ? [
        { label: '建筑名称', value: text(object.value.name || object.value.objectName) },
        { label: '所属客户', value: text(object.value.customerName || selectedCustomer.value) },
        { label: '建筑类型', value: text(object.value.type || object.value.objectTypeCode) },
        { label: '建筑面积', value: `${numberText(object.value.area)} m2` },
        { label: '楼层数', value: `${numberText(object.value.floors)} 层` },
        { label: '使用人数', value: `${numberText(object.value.users)} 人` },
        { label: '开放时间', value: text(object.value.openTime) },
        { label: '空调类型', value: text(object.value.acType) },
        { label: '照明类型', value: text(object.value.lightingType) },
        { label: '是否有分项计量', value: object.value.metering ? '是' : '否' }
      ]
    : [
        { label: '企业名称', value: text(object.value.name || object.value.objectName) },
        { label: '所属客户', value: text(object.value.customerName || selectedCustomer.value) },
        { label: '所属行业', value: text(object.value.industry || object.value.objectTypeCode) },
        { label: '主要产品', value: text(object.value.product) },
        { label: '年产值', value: `${numberText(object.value.outputValue)} 万元` },
        { label: '年产量', value: `${numberText(object.value.outputAmount)} 万件` },
        { label: '厂区面积', value: `${numberText(object.value.area)} m2` },
        { label: '员工人数', value: `${numberText(object.value.employees)} 人` },
        { label: '能源类型', value: text(Array.isArray(object.value.energyTypes) ? object.value.energyTypes.join('、') : object.value.energyTypes) },
        { label: '重点设备', value: text(object.value.keyDevices) }
      ]
)

const text = (value: any) => (value === undefined || value === null || value === '' ? '--' : value)
const numberText = (value: any) => {
  const numeric = Number(value)
  return Number.isFinite(numeric) && numeric > 0 ? numeric.toLocaleString() : '--'
}

const metricIcon = (code: string) => {
  if (code.includes('water')) return 'Watermelon'
  if (code.includes('carbon')) return 'Promotion'
  if (code.includes('night')) return 'Moon'
  return 'Lightning'
}

const profileMetrics = computed(() => {
  const remoteMetrics = Array.isArray(object.value.metrics) ? object.value.metrics : []
  const base = remoteMetrics.map((item: any, index: number) => ({
    label: item.metricName,
    value: Number(item.metricValue || 0).toLocaleString(),
    unit: item.unit,
    trend: item.statusCode === 'warn' ? '需关注' : '正常',
    icon: metricIcon(item.metricCode || ''),
    color: ['#0b64d8', '#0ea5e9', '#7c3aed', '#12b8c8'][index % 4]
  }))
  return [
    ...base,
    { label: '周末用电占比', value: object.value.weekendRatio || 0, unit: '%', trend: '正常', icon: 'Calendar', color: '#f59e0b' },
    { label: '异常问题数量', value: object.value.alertCount || 0, unit: '个', trend: '优先处理', icon: 'Warning', color: '#ef4444' },
    { label: '推荐项目数量', value: object.value.projectCount || 0, unit: '项', trend: '可转化', icon: 'Opportunity', color: '#20b486' }
  ].slice(0, 8)
})

const trendRows = computed(() => {
  if (energy.value.length) return energy.value
  return []
})

const electricityOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 50, right: 20, top: 30, bottom: 28 },
  xAxis: { type: 'category', data: trendRows.value.map((item) => item.month || item.label) },
  yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed' } } },
  series: [{ name: '用电量', type: 'line', smooth: true, data: trendRows.value.map((item) => Number(item.electricity || 0)), color: '#0b64d8' }]
}))

const waterOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 44, right: 20, top: 30, bottom: 28 },
  xAxis: { type: 'category', data: trendRows.value.map((item) => item.month || item.label) },
  yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed' } } },
  series: [{ name: '用水量', type: 'line', smooth: true, data: trendRows.value.map((item) => Number(item.water || 0)), color: '#12b8c8' }]
}))

const energyStructureOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 10, top: 'center', orient: 'vertical' },
  series: [{ type: 'pie', radius: ['42%', '70%'], center: ['34%', '50%'], data: object.value.energyStructure || [] }]
}))

const alertOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 8, top: 'center', orient: 'vertical' },
  series: [
    {
      type: 'pie',
      radius: ['42%', '70%'],
      center: ['34%', '50%'],
      data: object.value.alertDistribution || []
    }
  ],
  graphic: [{ type: 'text', left: '27%', top: '45%', style: { text: `${object.value.alertCount || 0} 个\n异常问题`, textAlign: 'center', fill: '#17325f', fontSize: 13, fontWeight: 700 } }]
}))

const conclusions = computed(() => {
  const remote = Array.isArray(object.value.conclusions) ? object.value.conclusions : []
  const rows = remote.map((item: any) => ({
    icon: item.severityCode === 'medium' ? 'Warning' : 'CircleCheck',
    type: item.severityCode === 'medium' ? 'warn' : 'good',
    text: item.content
  }))
  if (rows.length) return rows
  return object.value.conclusion ? [{ icon: 'Warning', type: 'warn', text: object.value.conclusion }] : []
})

const suggestionCards = computed(() =>
  (object.value.suggestions || []).map((item: any, index: number) => ({
    name: item.type || item.name,
    desc: item.name,
    energy: `${Number(item.estimatedSaving || 0).toLocaleString()} ${item.estimatedSavingUnit || 'kWh'}`,
    rate: `${item.estimatedRate || 0}%`,
    payback: `${item.paybackPeriod || 0} 年`,
    icon: item.type?.includes('水') ? 'Watermelon' : index % 2 ? 'Opportunity' : 'Cpu',
    color: item.type?.includes('水') ? '#0ea5e9' : index % 2 ? '#69bf3b' : '#0b64d8'
  }))
)
</script>

<style scoped>
.profile-actions {
  display: grid;
  grid-template-columns: minmax(180px, 1fr) 130px minmax(230px, 1.1fr) 300px auto;
  gap: 16px;
  align-items: center;
}

.profile-hero {
  display: grid;
  grid-template-columns: minmax(0, 1.24fr) minmax(420px, 0.76fr);
  gap: 16px;
  align-items: stretch;
}

.object-info {
  display: grid;
  grid-template-columns: 220px minmax(0, 1fr);
  gap: 18px;
  margin-top: 16px;
  align-items: start;
}

.object-photo {
  height: 220px;
  overflow: hidden;
  border-radius: 8px;
  background: linear-gradient(180deg, #dbeeff, #f7fbff);
}

.photo-building {
  position: relative;
  height: 220px;
  background: linear-gradient(180deg, #b8ddff 0 42%, #eef7ff 42% 100%);
}

.photo-building::before {
  content: "";
  position: absolute;
  inset: 58px 24px 22px;
  border-radius: 6px 6px 0 0;
  background: linear-gradient(90deg, #c6d3df 0 18%, #f9fbfd 18% 30%, #9fb8ce 30% 48%, #f9fbfd 48% 60%, #8ea9c0 60%);
  box-shadow: 0 16px 26px rgb(20 54 93 / 18%);
}

.photo-building span {
  position: absolute;
  bottom: 34px;
  width: 18px;
  height: 70px;
  background: rgb(255 255 255 / 70%);
}

.photo-building span:nth-child(1) {
  left: 64px;
}

.photo-building span:nth-child(2) {
  left: 108px;
}

.photo-building span:nth-child(3) {
  left: 154px;
}

.object-fields {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  border-left: 1px solid var(--zk-border);
  min-width: 0;
}

.object-fields div {
  display: grid;
  grid-template-columns: 86px minmax(0, 1fr);
  gap: 12px;
  min-width: 0;
  padding: 12px 14px;
  border-bottom: 1px solid var(--zk-border);
  color: var(--zk-muted);
  font-size: 13px;
}

.object-fields strong {
  min-width: 0;
  color: #17325f;
  font-weight: 600;
  line-height: 1.45;
  overflow-wrap: break-word;
  word-break: normal;
}

.score-main {
  display: grid;
  grid-template-columns: 190px 150px;
  justify-content: center;
  gap: 26px;
  margin-bottom: 10px;
  text-align: center;
}

.score-main > div:first-child {
  display: grid;
  justify-items: center;
  gap: 10px;
}

.score-trend {
  color: var(--zk-green);
  font-size: 13px;
}

.grade-badge {
  align-self: center;
  width: 120px;
  height: 120px;
  display: grid;
  place-items: center;
  align-content: center;
  border-radius: 50%;
  color: #fff;
}

.grade-badge strong {
  font-size: 42px;
  line-height: 1;
}

.grade-badge span,
.grade-badge small {
  display: block;
  margin-top: 4px;
}

.grade-badge small {
  font-size: 11px;
  opacity: 0.86;
}

.profile-metric-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.profile-metric-grid :deep(.metric-card) {
  min-height: 76px;
  padding: 10px 12px;
}

.profile-metric-grid :deep(.metric-icon) {
  width: 36px;
  height: 36px;
  font-size: 18px;
}

.profile-metric-grid :deep(.metric-value) {
  font-size: 18px;
}

.conclusion-panel {
  display: grid;
  gap: 12px;
  align-content: start;
}

.conclusion-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 14px 16px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
  background: #f8fbff;
  color: #33445f;
  font-size: 14px;
  line-height: 1.65;
}

.conclusion-row .el-icon {
  flex: 0 0 auto;
  margin-top: 3px;
}

.conclusion-row span {
  min-width: 0;
  overflow-wrap: break-word;
}

.conclusion-row.good .el-icon {
  color: #0b64d8;
}

.conclusion-row.warn .el-icon {
  color: #f59e0b;
}

.conclusion-row.danger .el-icon {
  color: #ef4444;
}

@media (max-width: 1180px) {
  .profile-actions,
  .profile-hero,
  .object-info,
  .object-fields,
  .score-main {
    grid-template-columns: 1fr;
  }
}
</style>
