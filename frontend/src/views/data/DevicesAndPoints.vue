<template>
  <div class="merged-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">设备与测点</h1>
        <div class="page-subtitle">统一维护采集设备、业务测点和分析/体检参与状态</div>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="merged-tabs">
      <el-tab-pane label="设备台账" name="devices">
        <Devices />
      </el-tab-pane>
      <el-tab-pane label="测点管理" name="points">
        <MeasurePoints />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Devices from './Devices.vue'
import MeasurePoints from './MeasurePoints.vue'

const route = useRoute()
const router = useRouter()
const allowedTabs = ['devices', 'points']
const activeTab = ref(allowedTabs.includes(String(route.query.tab)) ? String(route.query.tab) : 'devices')

watch(
  () => route.query.tab,
  (tab) => {
    if (allowedTabs.includes(String(tab))) activeTab.value = String(tab)
  }
)

watch(activeTab, (tab) => {
  router.replace({ path: route.path, query: tab === 'devices' ? {} : { tab } })
})
</script>

<style scoped>
.merged-tabs :deep(.page-header) {
  display: none;
}

.merged-tabs :deep(.page) {
  display: grid;
  gap: 16px;
}

.merged-tabs :deep(.import-page) {
  padding-top: 0;
}
</style>
