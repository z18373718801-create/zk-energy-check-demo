<template>
  <ModuleListPage
    title="企业管理"
    subtitle="维护园区企业档案，支撑企业能碳画像和能碳体检"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="grade"
    chart-key="industry"
    chart-title="行业类别分布"
    distribution-title="能碳服务摘要"
    :distribution-items="distributionItems"
    add-text="新增企业"
    secondary-action="生成能碳画像"
    batch-action="批量体检"
    resource="enterprises"
    @refresh="load"
  />
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const columns = [
  { prop: 'name', label: '企业名称', width: 220 },
  { prop: 'industry', label: '行业类别', tag: true },
  { prop: 'product', label: '主要产品' },
  { prop: 'outputValue', label: '年产值(万元)' },
  { prop: 'area', label: '建筑面积(m2)' },
  { prop: 'employees', label: '员工人数' },
  { prop: 'energyTypes', label: '主要能源' },
  { prop: 'score', label: '能碳评分' },
  { prop: 'grade', label: '等级', tag: true }
]
const metrics = [
  { label: '企业总数', value: 3, unit: '家', trend: '+5%', icon: 'HomeFilled', color: '#0b64d8' },
  { label: '总产值', value: '26,500', unit: '万元', trend: '+9%', icon: 'Money', color: '#20b486' },
  { label: '重点设备', value: 11, unit: '类', trend: '+3', icon: 'Cpu', color: '#f59e0b' },
  { label: '碳服务需求', value: 2, unit: '家', trend: '+1', icon: 'Promotion', color: '#7c3aed' }
]
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入企业名称/产品' },
  { key: 'industry', type: 'select' as const, placeholder: '行业类别', options: ['机械制造', '电子', '食品'] },
  { key: 'grade', type: 'select' as const, placeholder: '能碳等级', options: ['A', 'B', 'C', 'D'] },
  { key: 'energy', type: 'select' as const, placeholder: '能源类型', options: ['电', '水', '气', '压缩空气'] },
  { key: 'date', type: 'date' as const, placeholder: '建档日期' }
]
const distributionItems = [
  { name: 'B级企业', value: 1, color: '#20b486' },
  { name: 'C级企业', value: 1, color: '#f59e0b' },
  { name: 'D级企业', value: 1, color: '#ef4444' },
  { name: '高耗设备企业', value: 3, color: '#7c3aed' }
]
const load = async () => { rows.value = await api.getEnterprises() }
onMounted(load)
</script>
