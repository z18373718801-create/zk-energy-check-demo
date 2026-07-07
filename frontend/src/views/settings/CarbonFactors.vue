<template>
  <ModuleListPage
    title="碳排因子设置"
    subtitle="维护电、水、气等基础碳排估算因子，V1 只做基础估算"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    filter-in-table
    overview-key="energy"
    chart-key="energy"
    chart-title="能源因子分布"
    distribution-title="估算口径摘要"
    :distribution-items="distributionItems"
    add-text="新增因子"
    resource="carbon-factors"
    @refresh="load"
  />
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const summary = ref<any>({})
const load = async () => {
  const [rowData, summaryData] = await Promise.all([api.getCarbonFactors(), api.getResourceSummary('carbon-factors')])
  rows.value = rowData
  summary.value = summaryData
}
onMounted(load)
const columns = [
  { prop: 'energy', label: '能源类型', tag: true },
  { prop: 'factor', label: '排放因子' },
  { prop: 'unit', label: '单位' },
  { prop: 'region', label: '适用区域' },
  { prop: 'status', label: '状态', tag: true }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入能源类型、因子、单位、区域、状态等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])
</script>
