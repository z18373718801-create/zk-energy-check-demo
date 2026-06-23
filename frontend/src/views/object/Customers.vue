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
    secondary-action="批量建档"
    batch-action="批量分配"
    resource="customers"
    @refresh="load"
  />
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const columns = [
  { prop: 'name', label: '客户名称', width: 180 },
  { prop: 'type', label: '客户类型', tag: true },
  { prop: 'region', label: '所在地区' },
  { prop: 'contact', label: '联系人' },
  { prop: 'phone', label: '联系电话' },
  { prop: 'stage', label: '服务阶段', tag: true },
  { prop: 'mode', label: '合作模式' }
]
const metrics = [
  { label: '客户总数', value: 3, unit: '家', trend: '+12%', icon: 'User', color: '#0b64d8' },
  { label: '体检阶段', value: 1, unit: '家', trend: '+1', icon: 'FirstAidKit', color: '#20b486' },
  { label: '方案阶段', value: 1, unit: '家', trend: '稳定', icon: 'Document', color: '#f59e0b' },
  { label: '托管意向', value: 1, unit: '家', trend: '+1', icon: 'Connection', color: '#7c3aed' }
]
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入客户名称/联系人' },
  { key: 'type', type: 'select' as const, placeholder: '客户类型', options: ['学校', '医院', '园区', '企业', '机关'] },
  { key: 'stage', type: 'select' as const, placeholder: '服务阶段', options: ['初访', '体检', '方案', '实施', '托管'] },
  { key: 'mode', type: 'select' as const, placeholder: '合作模式', options: ['体检', '托管', '改造'] },
  { key: 'date', type: 'date' as const, placeholder: '创建日期' }
]
const distributionItems = [
  { name: '初访客户', value: 1, color: '#0b64d8' },
  { name: '体检推进', value: 1, color: '#20b486' },
  { name: '方案沟通', value: 1, color: '#f59e0b' },
  { name: '可转化项目', value: 2, color: '#7c3aed' }
]
const load = async () => { rows.value = await api.getCustomers() }
onMounted(load)
</script>
