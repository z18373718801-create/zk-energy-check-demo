<template>
  <ModuleListPage
    title="角色管理"
    subtitle="配置不同业务角色的数据、菜单和操作权限"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    filter-in-table
    overview-key="status"
    chart-key="status"
    chart-title="角色启用状态"
    distribution-title="权限摘要"
    :distribution-items="distributionItems"
    add-text="新增角色"
    resource="roles"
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
  const [rowData, summaryData] = await Promise.all([api.getRoles(), api.getResourceSummary('roles')])
  rows.value = rowData
  summary.value = summaryData
}
onMounted(load)
const columns = [
  { prop: 'name', label: '角色名称' },
  { prop: 'users', label: '用户数' },
  { prop: 'menuCount', label: '菜单权限数' },
  { prop: 'status', label: '状态', tag: true }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入角色名称、用户数、菜单权限、状态等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])
</script>
