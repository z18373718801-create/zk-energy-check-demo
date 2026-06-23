<template>
  <div class="merged-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">账号权限</h1>
        <div class="page-subtitle">统一维护系统账号、业务角色和权限分配</div>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="merged-tabs">
      <el-tab-pane label="用户管理" name="users">
        <Users />
      </el-tab-pane>
      <el-tab-pane label="角色管理" name="roles">
        <Roles />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import Users from './Users.vue'
import Roles from './Roles.vue'

const activeTab = ref('users')
</script>

<style scoped>
.merged-tabs :deep(.page-header) {
  display: none;
}

.merged-tabs :deep(.page) {
  display: grid;
  gap: 16px;
}
</style>
