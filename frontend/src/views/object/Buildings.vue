<template>
  <ModuleListPage
    title="建筑管理"
    subtitle="维护建筑基础信息，支撑建筑能源画像和能效体检"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="grade"
    chart-key="type"
    chart-title="建筑类型分布"
    distribution-title="能效等级摘要"
    :distribution-items="distributionItems"
    add-text="新增建筑"
    resource="buildings"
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
  { prop: 'name', label: '建筑名称', width: 180 },
  { prop: 'customerName', label: '所属客户', width: 180 },
  { prop: 'type', label: '建筑类型', tag: true },
  { prop: 'area', label: '建筑面积(m2)' },
  { prop: 'floors', label: '楼层数' },
  { prop: 'users', label: '使用人数' },
  { prop: 'openTime', label: '开放时间' },
  { prop: 'acType', label: '空调类型' },
  { prop: 'score', label: '能效评分' },
  { prop: 'grade', label: '等级', tag: true }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入建筑名称、所属客户等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])
const load = async () => {
  const [rowData, summaryData] = await Promise.all([api.getBuildings(), api.getResourceSummary('buildings')])
  rows.value = rowData
  summary.value = summaryData
}
const goCustomerDetail = (row: Record<string, any>) => {
  if (!row.customerId) return
  router.push({ path: `/basic/customers/${row.customerId}`, query: { objectType: 'building', objectId: row.id } })
}
onMounted(load)
</script>
