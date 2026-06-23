<template>
  <div class="rank-list">
    <div v-for="(item, index) in displayItems" :key="item.name" class="rank-row">
      <span class="rank-index">{{ index + 1 }}</span>
      <span class="rank-name">{{ item.name }}</span>
      <div class="rank-track">
        <i :style="{ width: `${Math.max(8, (item.value / maxValue) * 100)}%`, background: color }"></i>
      </div>
      <strong>{{ format(item.value) }}</strong>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    items: { name: string; value: number }[]
    color?: string
    limit?: number
  }>(),
  {
    color: '#0b64d8',
    limit: 10
  }
)

const displayItems = computed(() => props.items.slice(0, props.limit))
const maxValue = computed(() => Math.max(...displayItems.value.map((item) => item.value), 1))
const format = (value: number) => value.toLocaleString()
</script>

<style scoped>
.rank-list {
  display: grid;
  gap: 10px;
}

.rank-row {
  display: grid;
  grid-template-columns: 22px minmax(92px, 1fr) minmax(76px, 0.78fr) max-content;
  align-items: center;
  gap: 8px;
  min-width: 0;
  color: #32445f;
  font-size: 13px;
}

.rank-index {
  color: var(--zk-muted);
  text-align: right;
}

.rank-name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-track {
  min-width: 76px;
  height: 9px;
  overflow: hidden;
  border-radius: 999px;
  background: #edf3fb;
}

.rank-track i {
  display: block;
  height: 100%;
  border-radius: inherit;
}

strong {
  color: #213653;
  font-size: 12px;
  text-align: right;
  white-space: nowrap;
}
</style>
