<template>
  <ModuleListPage
    title="设备台账"
    subtitle="管理电表、水表、气表、空调回路、空压机、水泵等设备"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="status"
    chart-key="type"
    chart-title="设备类型分布"
    distribution-title="接入状态摘要"
    :distribution-items="distributionItems"
    add-text="新增设备"
    resource="devices"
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
  { prop: 'name', label: '设备名称', width: 240 },
  { prop: 'code', label: '设备编号' },
  { prop: 'type', label: '设备类型', tag: true },
  { prop: 'objectType', label: '所属对象类型' },
  { prop: 'objectName', label: '所属对象名称', width: 180 },
  { prop: 'location', label: '安装位置' },
  { prop: 'communication', label: '通讯方式', tag: true },
  { prop: 'status', label: '在线状态', tag: true }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入设备名称、编号、所属对象等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])
const load = async () => {
  const [rowData, summaryData] = await Promise.all([api.getDevices(), api.getResourceSummary('devices')])
  rows.value = rowData
  summary.value = summaryData
}
onMounted(load)
</script>
