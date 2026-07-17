<template>
  <ModuleListPage
    title="测点管理"
    subtitle="维护能耗数据和运行数据的最小采集单元"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="energyType"
    chart-key="dataType"
    chart-title="测点数据类型分布"
    distribution-title="测点用途摘要"
    :distribution-items="distributionItems"
    add-text="新增测点"
    resource="measure-points"
    filter-in-table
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
  { prop: 'name', label: '测点名称', width: 260 },
  { prop: 'code', label: '测点编码' },
  { prop: 'deviceName', label: '所属设备', width: 220 },
  { prop: 'dataType', label: '数据类型', tag: true },
  { prop: 'unit', label: '单位' },
  { prop: 'energyType', label: '能源类型', tag: true },
  { prop: 'analysis', label: '参与分析' },
  { prop: 'check', label: '参与体检' }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入测点名称、编码、所属设备等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])
const load = async () => {
  const [rowData, summaryData] = await Promise.all([api.getMeasurePoints(), api.getResourceSummary('measure-points')])
  rows.value = rowData
  summary.value = summaryData
}
onMounted(load)
</script>
