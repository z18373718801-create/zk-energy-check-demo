<template>
  <ModuleListPage
    title="客户管理"
    subtitle="管理学校、医院、园区、企业、机关等服务对象"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="stage"
    chart-key="type"
    chart-title="客户类型分布"
    distribution-title="服务阶段摘要"
    :distribution-items="distributionItems"
    add-text="新增客户"
    resource="customers"
    filter-in-table
    view-mode="emit"
    edit-mode="emit"
    @view="goDetail"
    @edit="goDetail"
    @saved="handleSaved"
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
  { prop: 'name', label: '客户名称', width: 180 },
  { prop: 'type', label: '客户类型', tag: true },
  { prop: 'region', label: '所在地区' },
  { prop: 'contact', label: '联系人' },
  { prop: 'phone', label: '联系电话' },
  { prop: 'stage', label: '服务阶段', tag: true },
  { prop: 'mode', label: '合作模式' }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入客户名称、联系人、地区等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])
const load = async () => {
  const [rowData, summaryData] = await Promise.all([api.getCustomers(), api.getResourceSummary('customers')])
  rows.value = rowData
  summary.value = summaryData
}
const goDetail = (row: Record<string, any>) => {
  if (row.id) router.push(`/basic/customers/${row.id}`)
}
const handleSaved = (row: Record<string, any>, mode: 'create' | 'edit') => {
  if (mode === 'create' && row.id) router.push(`/basic/customers/${row.id}`)
}
onMounted(load)
</script>
