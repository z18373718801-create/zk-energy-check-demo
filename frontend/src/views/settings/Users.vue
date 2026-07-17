<template>
  <ModuleListPage
    title="用户管理"
    subtitle="维护系统管理员、项目经理和能效工程师三类账号"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    filter-in-table
    overview-key="role"
    chart-key="status"
    chart-title="用户状态分布"
    distribution-title="账号安全摘要"
    :distribution-items="distributionItems"
    add-text="新增用户"
    resource="users"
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
  const [rowData, summaryData] = await Promise.all([api.getUsers(), api.getResourceSummary('users')])
  rows.value = rowData
  summary.value = summaryData
}
onMounted(load)
const columns = [
  { prop: 'name', label: '用户名' },
  { prop: 'realName', label: '姓名' },
  { prop: 'role', label: '角色', tag: true },
  { prop: 'phone', label: '联系电话' },
  { prop: 'status', label: '状态', tag: true },
  { prop: 'lastLogin', label: '最近登录', width: 170 }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入用户名、姓名、角色、电话、状态等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])
</script>
