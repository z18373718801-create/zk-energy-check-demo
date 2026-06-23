<template>
  <div class="merged-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">体检报告</h1>
        <div class="page-subtitle">统一管理建筑体检报告、企业体检报告和月度能源简报</div>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="merged-tabs">
      <el-tab-pane label="建筑体检报告" name="building">
        <BuildingReports />
      </el-tab-pane>
      <el-tab-pane label="企业体检报告" name="enterprise">
        <EnterpriseReports />
      </el-tab-pane>
      <el-tab-pane label="月度能源简报" name="monthly">
        <MonthlyReports />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import BuildingReports from './BuildingReports.vue'
import EnterpriseReports from './EnterpriseReports.vue'
import MonthlyReports from './MonthlyReports.vue'

const activeTab = ref('building')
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
