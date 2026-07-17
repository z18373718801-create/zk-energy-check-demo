<template>
  <ModuleListPage
    title="企业管理"
    subtitle="维护园区企业档案，支撑企业能碳画像和能碳体检"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="grade"
    chart-key="industry"
    chart-title="行业类别分布"
    distribution-title="能碳服务摘要"
    :distribution-items="distributionItems"
    add-text="新增企业"
    resource="enterprises"
    filter-in-table
    view-mode="emit"
    @view="goCustomerDetail"
    @refresh="load"
  />
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const summary = ref<any>({})
const router = useRouter()
const columns = [
  { prop: 'name', label: '企业名称', width: 220 },
  { prop: 'customerName', label: '所属客户', width: 180 },
  { prop: 'industry', label: '行业类别', tag: true },
  { prop: 'product', label: '主要产品' },
  { prop: 'outputValue', label: '年产值(万元)' },
  { prop: 'area', label: '建筑面积(m2)' },
  { prop: 'employees', label: '员工人数' },
  { prop: 'energyTypes', label: '主要能源' },
  { prop: 'score', label: '能碳评分' },
  { prop: 'grade', label: '等级', tag: true }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入企业名称、客户名称、产品等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])
const load = async () => {
  const [rowData, summaryData] = await Promise.all([api.getEnterprises(), api.getResourceSummary('enterprises')])
  rows.value = rowData
  summary.value = summaryData
}
const goCustomerDetail = (row: Record<string, any>) => {
  if (!row.customerId) return
  router.push({ path: `/basic/customers/${row.customerId}`, query: { objectType: 'enterprise', objectId: row.id } })
}
onMounted(load)
</script>
