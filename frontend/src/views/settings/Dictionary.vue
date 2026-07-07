<template>
  <ModuleListPage
    title="数据字典"
    subtitle="维护客户类型、服务阶段、设备类型、能源类型、异常等级等枚举"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    filter-in-table
    overview-key="status"
    chart-key="name"
    chart-title="字典类型分布"
    distribution-title="字典维护摘要"
    :distribution-items="distributionItems"
    add-text="新增字典"
    resource="dictionaries"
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
  const [rowData, summaryData] = await Promise.all([api.getDictionaries(), api.getResourceSummary('dictionaries')])
  rows.value = rowData
  summary.value = summaryData
}
onMounted(load)
const columns = [
  { prop: 'code', label: '字典编码' },
  { prop: 'name', label: '字典名称' },
  { prop: 'values', label: '字典值', width: 420 },
  { prop: 'status', label: '状态', tag: true }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入字典编码、字典名称、字典值、状态等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])
</script>
