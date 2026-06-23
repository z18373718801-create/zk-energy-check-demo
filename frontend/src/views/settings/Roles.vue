<template>
  <ModuleListPage
    title="角色管理"
    subtitle="配置不同业务角色的数据、菜单和操作权限"
    :rows="rows"
    :columns="columns"
    :metrics="metrics"
    :filters="filters"
    overview-key="status"
    chart-key="status"
    chart-title="角色启用状态"
    distribution-title="权限摘要"
    :distribution-items="distributionItems"
    add-text="新增角色"
    secondary-action="权限分配"
    batch-action="批量授权"
    resource="roles"
    @refresh="load"
  />
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const load = async () => { rows.value = await api.getRoles() }
onMounted(load)
const columns = [
  { prop: 'name', label: '角色名称' },
  { prop: 'users', label: '用户数' },
  { prop: 'menuCount', label: '菜单权限数' },
  { prop: 'status', label: '状态', tag: true }
]
const metrics = computed(() => [
  { label: '角色数量', value: rows.value.length, unit: '类', trend: '稳定', icon: 'Avatar', color: '#0b64d8' },
  { label: '菜单权限', value: rows.value.reduce((sum, row) => sum + Number(row.menuCount || 0), 0), unit: '项', trend: '+23', icon: 'Menu', color: '#20b486' },
  { label: '启用角色', value: rows.value.filter((row) => row.status === '启用').length, unit: '类', trend: '100%', icon: 'CircleCheck', color: '#7c3aed' },
  { label: '待分配', value: rows.value.filter((row) => Number(row.users || 0) === 0).length, unit: '类', trend: '关注', icon: 'Warning', color: '#f59e0b' }
])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入角色名称' },
  { key: 'status', type: 'select' as const, placeholder: '状态', options: ['启用', '停用'] },
  { key: 'permission', type: 'select' as const, placeholder: '权限范围', options: ['全部菜单', '报告', 'AI体检', '客户管理'] },
  { key: 'date', type: 'date' as const, placeholder: '创建日期' }
]
const distributionItems = [
  { name: '全部权限', value: 1, color: '#0b64d8' },
  { name: '业务权限', value: 2, color: '#20b486' },
  { name: '查看权限', value: 1, color: '#f59e0b' },
  { name: '启用角色', value: 4, color: '#7c3aed' }
]
</script>
