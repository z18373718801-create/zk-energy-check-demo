<template>
  <ModuleListPage
    title="用户管理"
    subtitle="维护系统管理员、项目经理、能效工程师、销售/客户经理和客户查看账号"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="role"
    chart-key="status"
    chart-title="用户状态分布"
    distribution-title="账号安全摘要"
    :distribution-items="distributionItems"
    add-text="新增用户"
    secondary-action="重置密码"
    batch-action="批量停用"
    resource="users"
    @refresh="load"
  />
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const load = async () => { rows.value = await api.getUsers() }
onMounted(load)
const columns = [
  { prop: 'name', label: '用户名' },
  { prop: 'realName', label: '姓名' },
  { prop: 'role', label: '角色', tag: true },
  { prop: 'phone', label: '联系电话' },
  { prop: 'status', label: '状态', tag: true },
  { prop: 'lastLogin', label: '最近登录', width: 170 }
]
const metrics = computed(() => [
  { label: '用户总数', value: rows.value.length, unit: '人', trend: '+1', icon: 'User', color: '#0b64d8' },
  { label: '启用用户', value: rows.value.filter((row) => row.status === '启用').length, unit: '人', trend: '100%', icon: 'CircleCheck', color: '#20b486' },
  { label: '角色数量', value: new Set(rows.value.map((row) => row.role)).size, unit: '类', trend: '稳定', icon: 'Avatar', color: '#7c3aed' },
  { label: '今日登录', value: rows.value.filter((row) => String(row.lastLogin || '').startsWith('2026-06-18')).length, unit: '人', trend: '+2', icon: 'Clock', color: '#f59e0b' }
])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入用户名/姓名' },
  { key: 'role', type: 'select' as const, placeholder: '角色', options: ['系统管理员', '项目经理', '能效工程师', '销售/客户经理'] },
  { key: 'status', type: 'select' as const, placeholder: '状态', options: ['启用', '停用'] },
  { key: 'date', type: 'date' as const, placeholder: '最近登录' }
]
const distributionItems = [
  { name: '管理员', value: 1, color: '#0b64d8' },
  { name: '业务人员', value: 2, color: '#20b486' },
  { name: '今日登录', value: 2, color: '#f59e0b' },
  { name: '启用账号', value: 3, color: '#7c3aed' }
]
</script>
