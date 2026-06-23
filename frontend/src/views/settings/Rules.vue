<template>
  <ModuleListPage
    title="诊断规则设置"
    subtitle="维护用电、用水、建筑、企业四类专家诊断规则和阈值"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="category"
    chart-key="category"
    chart-title="规则类型分布"
    distribution-title="规则启用摘要"
    :distribution-items="distributionItems"
    add-text="新增规则"
    secondary-action="规则试算"
    batch-action="批量启停"
    resource="rules"
    @refresh="load"
  />
</template>
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const columns = [
  { prop: 'code', label: '规则编号' },
  { prop: 'name', label: '规则名称', width: 180 },
  { prop: 'category', label: '规则类型', tag: true },
  { prop: 'logic', label: '判断逻辑', width: 360 },
  { prop: 'threshold', label: '阈值' },
  { prop: 'enabled', label: '启用' }
]
const metrics = [
  { label: '规则总数', value: 23, unit: '条', trend: '达标', icon: 'SetUp', color: '#0b64d8' },
  { label: '用电规则', value: 8, unit: '条', trend: '达标', icon: 'Lightning', color: '#f59e0b' },
  { label: '用水规则', value: 5, unit: '条', trend: '达标', icon: 'Watermelon', color: '#20b486' },
  { label: '建筑/企业', value: 10, unit: '条', trend: '达标', icon: 'OfficeBuilding', color: '#7c3aed' }
]
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入规则编号/名称' },
  { key: 'category', type: 'select' as const, placeholder: '规则类型', options: ['用电', '用水', '建筑', '企业'] },
  { key: 'enabled', type: 'select' as const, placeholder: '启用状态', options: ['启用', '停用'] },
  { key: 'date', type: 'date' as const, placeholder: '更新时间' }
]
const distributionItems = [
  { name: '用电规则', value: 8, color: '#0b64d8' },
  { name: '用水规则', value: 5, color: '#0ea5e9' },
  { name: '建筑规则', value: 5, color: '#20b486' },
  { name: '企业规则', value: 5, color: '#7c3aed' }
]
const load = async () => { rows.value = await api.getRules() }
onMounted(load)
</script>
