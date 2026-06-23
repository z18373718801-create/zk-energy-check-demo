<template>
  <ModuleListPage
    title="数据字典"
    subtitle="维护客户类型、服务阶段、设备类型、能源类型、异常等级等枚举"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="status"
    chart-key="name"
    chart-title="字典类型分布"
    distribution-title="字典维护摘要"
    :distribution-items="distributionItems"
    add-text="新增字典"
    secondary-action="刷新缓存"
    batch-action="批量启用"
    resource="dictionaries"
    @refresh="load"
  />
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const load = async () => { rows.value = await api.getDictionaries() }
onMounted(load)
const columns = [
  { prop: 'code', label: '字典编码' },
  { prop: 'name', label: '字典名称' },
  { prop: 'values', label: '字典值', width: 420 },
  { prop: 'status', label: '状态', tag: true }
]
const metrics = computed(() => [
  { label: '字典数量', value: rows.value.length, unit: '类', trend: '+4', icon: 'Collection', color: '#0b64d8' },
  { label: '字典项', value: rows.value.reduce((sum, row) => sum + Number(row.itemCount || 0), 0), unit: '个', trend: '+28', icon: 'Tickets', color: '#20b486' },
  { label: '启用', value: rows.value.filter((row) => row.status === '启用').length, unit: '类', trend: '100%', icon: 'CircleCheck', color: '#7c3aed' },
  { label: '待维护', value: 0, unit: '类', trend: '正常', icon: 'Setting', color: '#f59e0b' }
])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入字典编码/名称' },
  { key: 'name', type: 'select' as const, placeholder: '字典类型', options: ['客户类型', '服务阶段', '设备类型', '能源类型'] },
  { key: 'status', type: 'select' as const, placeholder: '状态', options: ['启用', '停用'] },
  { key: 'date', type: 'date' as const, placeholder: '维护日期' }
]
const distributionItems = [
  { name: '客户对象', value: 6, color: '#0b64d8' },
  { name: '服务阶段', value: 5, color: '#20b486' },
  { name: '设备类型', value: 5, color: '#f59e0b' },
  { name: '能源类型', value: 5, color: '#7c3aed' }
]
</script>
