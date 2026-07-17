<template>
  <ModuleListPage
    title="诊断规则设置"
    subtitle="维护用电、用水、建筑、企业四类专家诊断规则和阈值"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    filter-in-table
    overview-key="category"
    chart-key="category"
    chart-title="规则类型分布"
    distribution-title="规则启用摘要"
    :distribution-items="distributionItems"
    add-text="新增规则"
    resource="rules"
    @refresh="load"
  />
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const summary = ref<any>({})
const columns = [
  { prop: 'code', label: '规则编号' },
  { prop: 'name', label: '规则名称', width: 180 },
  { prop: 'category', label: '规则类型', tag: true },
  { prop: 'logic', label: '判断逻辑', width: 360 },
  { prop: 'threshold', label: '阈值' },
  { prop: 'enabled', label: '启用' }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入规则编号、名称、类型、逻辑、阈值等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])
const load = async () => {
  const [rowData, summaryData] = await Promise.all([api.getRules(), api.getResourceSummary('rules')])
  rows.value = rowData
  summary.value = summaryData
}
onMounted(load)
</script>
