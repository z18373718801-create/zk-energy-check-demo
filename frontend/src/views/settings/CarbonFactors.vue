<template>
  <ModuleListPage
    title="碳排因子设置"
    subtitle="维护电、水、气等基础碳排估算因子，V1 只做基础估算"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="energy"
    chart-key="energy"
    chart-title="能源因子分布"
    distribution-title="估算口径摘要"
    :distribution-items="distributionItems"
    add-text="新增因子"
    secondary-action="因子校验"
    batch-action="批量启用"
    resource="carbon-factors"
    @refresh="load"
  />
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const load = async () => { rows.value = await api.getCarbonFactors() }
onMounted(load)
const columns = [
  { prop: 'energy', label: '能源类型', tag: true },
  { prop: 'factor', label: '排放因子' },
  { prop: 'unit', label: '单位' },
  { prop: 'region', label: '适用区域' },
  { prop: 'status', label: '状态', tag: true }
]
const metrics = computed(() => [
  { label: '因子数量', value: rows.value.length, unit: '项', trend: '+3', icon: 'Promotion', color: '#0b64d8' },
  { label: '启用因子', value: rows.value.filter((row) => row.status === '启用').length, unit: '项', trend: '100%', icon: 'CircleCheck', color: '#20b486' },
  { label: '电力因子', value: rows.value.find((row) => row.energy === '电')?.factor ?? 0, unit: '', trend: '华东', icon: 'Lightning', color: '#f59e0b' },
  { label: '估算口径', value: '基础', unit: '', trend: '非核证', icon: 'Warning', color: '#ef4444' }
])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入能源类型/区域' },
  { key: 'energy', type: 'select' as const, placeholder: '能源类型', options: ['电', '天然气', '水'] },
  { key: 'region', type: 'select' as const, placeholder: '适用区域', options: ['华东区域', '全国默认'] },
  { key: 'status', type: 'select' as const, placeholder: '状态', options: ['启用', '停用'] }
]
const distributionItems = [
  { name: '电力因子', value: 1, color: '#0b64d8' },
  { name: '燃气因子', value: 1, color: '#f59e0b' },
  { name: '水耗因子', value: 1, color: '#0ea5e9' },
  { name: '启用比例', value: '100%', color: '#20b486' }
]
</script>
