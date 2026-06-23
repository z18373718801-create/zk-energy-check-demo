<template>
  <ModuleListPage
    title="建筑管理"
    subtitle="维护建筑基础信息，支撑建筑能源画像和 AI 能效体检"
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
    secondary-action="生成画像"
    batch-action="批量体检"
    resource="buildings"
    @refresh="load"
  />
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const columns = [
  { prop: 'name', label: '建筑名称', width: 180 },
  { prop: 'type', label: '建筑类型', tag: true },
  { prop: 'area', label: '建筑面积(m2)' },
  { prop: 'floors', label: '楼层数' },
  { prop: 'users', label: '使用人数' },
  { prop: 'openTime', label: '开放时间' },
  { prop: 'acType', label: '空调类型' },
  { prop: 'score', label: '能效评分' },
  { prop: 'grade', label: '等级', tag: true }
]
const metrics = [
  { label: '建筑总数', value: 5, unit: '栋', trend: '+8%', icon: 'OfficeBuilding', color: '#0b64d8' },
  { label: '总面积', value: '95,900', unit: 'm2', trend: '+6%', icon: 'Grid', color: '#20b486' },
  { label: 'A级/B级', value: 2, unit: '栋', trend: '+1', icon: 'Medal', color: '#f59e0b' },
  { label: '待整改', value: 1, unit: '栋', trend: '-1', icon: 'Warning', color: '#ef4444' }
]
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入建筑名称' },
  { key: 'type', type: 'select' as const, placeholder: '建筑类型', options: ['学校教学楼', '公共建筑', '医院', '办公'] },
  { key: 'grade', type: 'select' as const, placeholder: '能效等级', options: ['A', 'B', 'C', 'D'] },
  { key: 'metering', type: 'select' as const, placeholder: '分项计量', options: ['是', '否'] },
  { key: 'date', type: 'date' as const, placeholder: '建档日期' }
]
const distributionItems = [
  { name: '良好及以上', value: 2, color: '#20b486' },
  { name: '一般建筑', value: 2, color: '#f59e0b' },
  { name: '待整改建筑', value: 1, color: '#ef4444' },
  { name: '已接入水表', value: 5, color: '#0ea5e9' }
]
const load = async () => { rows.value = await api.getBuildings() }
onMounted(load)
</script>
