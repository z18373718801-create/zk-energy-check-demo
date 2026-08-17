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
    create-mode="emit"
    edit-mode="emit"
    @create="openCreate"
    @edit="openEdit"
    @refresh="load"
  />

  <el-dialog v-model="dialogVisible" :title="editingUser ? '编辑用户' : '新增用户'" width="620px" destroy-on-close>
    <el-form :model="form" label-width="110px">
      <el-form-item label="用户名" required>
        <el-input v-model="form.name" :disabled="Boolean(editingUser)" placeholder="请输入登录用户名" />
      </el-form-item>
      <el-form-item v-if="!editingUser" label="登录密码" required>
        <el-input v-model="form.password" type="password" show-password placeholder="请输入登录密码" />
      </el-form-item>
      <el-form-item label="姓名">
        <el-input v-model="form.realName" placeholder="请输入姓名" />
      </el-form-item>
      <el-form-item label="角色" required>
        <el-select v-model="form.role" style="width: 100%">
          <el-option label="系统管理员" value="系统管理员" />
          <el-option label="项目经理" value="项目经理" />
          <el-option label="能效工程师" value="能效工程师" />
        </el-select>
      </el-form-item>
      <el-form-item label="绑定公司">
        <el-select v-model="form.customerId" clearable filterable placeholder="请选择公司；清空即解除绑定" style="width: 100%">
          <el-option v-for="company in companies" :key="company.id" :label="company.name" :value="company.id" />
        </el-select>
        <div class="company-help">账号登录后，顶部账号卡片会显示这里绑定的公司名称。</div>
      </el-form-item>
      <el-form-item label="联系电话">
        <el-input v-model="form.phone" placeholder="请输入联系电话" />
      </el-form-item>
      <el-form-item label="邮箱">
        <el-input v-model="form.email" placeholder="请输入邮箱" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="form.status" style="width: 100%">
          <el-option label="启用" value="启用" />
          <el-option label="停用" value="停用" />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="saveUser">保存</el-button>
    </template>
  </el-dialog>
</template>
<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import ModuleListPage from '@/components/ModuleListPage.vue'
import { api } from '@/services/api'
const rows = ref<Record<string, any>[]>([])
const companies = ref<Record<string, any>[]>([])
const summary = ref<any>({})
const dialogVisible = ref(false)
const editingUser = ref<Record<string, any> | null>(null)
const saving = ref(false)
const form = reactive({ name: '', password: '', realName: '', role: '能效工程师', customerId: '' as string | number, phone: '', email: '', status: '启用' })
const load = async () => {
  const [rowData, summaryData, companyData] = await Promise.all([api.getUsers(), api.getResourceSummary('users'), api.getCustomers()])
  rows.value = rowData
  summary.value = summaryData
  companies.value = companyData
}
onMounted(load)
const columns = [
  { prop: 'name', label: '用户名' },
  { prop: 'realName', label: '姓名' },
  { prop: 'role', label: '角色', tag: true },
  { prop: 'companyName', label: '绑定公司', width: 180 },
  { prop: 'phone', label: '联系电话' },
  { prop: 'status', label: '状态', tag: true },
  { prop: 'lastLogin', label: '最近登录', width: 170 }
]
const metrics = computed(() => summary.value.metrics || [])
const filters = [
  { key: 'keyword', type: 'input' as const, placeholder: '请输入用户名、姓名、角色、电话、状态等关键词' }
]
const distributionItems = computed(() => summary.value.distributionItems || [])

const resetForm = (row?: Record<string, any>) => {
  Object.assign(form, {
    name: row?.name || '', password: '', realName: row?.realName || '', role: row?.role || '能效工程师',
    customerId: row?.customerId || '', phone: row?.phone || '', email: row?.email || '', status: row?.status || '启用'
  })
}
const openCreate = () => { editingUser.value = null; resetForm(); dialogVisible.value = true }
const openEdit = (row: Record<string, any>) => { editingUser.value = row; resetForm(row); dialogVisible.value = true }
const saveUser = async () => {
  if (!form.name.trim()) return ElMessage.warning('请输入用户名')
  if (!editingUser.value && !form.password) return ElMessage.warning('请输入登录密码')
  saving.value = true
  try {
    const payload = { ...form, customerId: form.customerId || null }
    if (editingUser.value) await api.updateResource('users', Number(editingUser.value.id), payload)
    else await api.createResource('users', payload)
    ElMessage.success(form.customerId ? '账号及公司绑定已保存' : '账号已保存，当前未绑定公司')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.company-help { margin-top: 6px; color: #7b8ba2; font-size: 12px; line-height: 1.5; }
</style>
