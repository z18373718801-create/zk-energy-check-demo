<template>
  <div class="metric-card panel">
    <div class="metric-icon" :style="{ color, background: softColor }">
      <el-icon><component :is="icon" /></el-icon>
    </div>
    <div class="metric-main">
      <div class="metric-label">{{ label }}</div>
      <div class="metric-value">
        {{ value }}<span>{{ unit }}</span>
      </div>
      <div class="metric-trend" :class="trend?.startsWith('-') || trend?.includes('下降') ? 'down' : 'up'">{{ trend || '稳定' }}</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  label: string
  value: string | number
  unit?: string
  trend?: string
  icon?: string
  color?: string
}>()

const softColor = computed(() => `${props.color || '#0b64d8'}18`)
</script>

<style scoped>
.metric-card {
  min-height: 88px;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
}

.metric-icon {
  width: 46px;
  height: 46px;
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  border-radius: 50%;
  font-size: 22px;
}

.metric-main {
  min-width: 0;
}

.metric-label {
  color: #435674;
  font-size: 13px;
  font-weight: 600;
}

.metric-value {
  margin-top: 5px;
  color: #14233f;
  font-size: 23px;
  font-weight: 800;
  line-height: 1;
}

.metric-value span {
  margin-left: 4px;
  color: var(--zk-muted);
  font-size: 12px;
  font-weight: 500;
}

.metric-trend {
  margin-top: 7px;
  font-size: 12px;
}

.metric-trend.up {
  color: var(--zk-green);
}

.metric-trend.down {
  color: var(--zk-red);
}
</style>
