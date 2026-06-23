<template>
  <div class="score-ring" :style="{ '--score-color': color, '--score-deg': `${normalized * 3.6}deg` }">
    <div class="score-core">
      <strong>{{ score }}</strong>
      <span>{{ unit }}</span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    score: number
    unit?: string
    color?: string
  }>(),
  {
    unit: '分',
    color: '#20b486'
  }
)

const normalized = computed(() => Math.max(0, Math.min(100, props.score)))
</script>

<style scoped>
.score-ring {
  width: 128px;
  height: 128px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: conic-gradient(var(--score-color) var(--score-deg), #e9eff8 0);
}

.score-core {
  width: 98px;
  height: 98px;
  display: grid;
  place-items: center;
  align-content: center;
  border-radius: 50%;
  background: #fff;
  box-shadow: inset 0 0 0 1px var(--zk-border);
}

strong {
  color: #15305e;
  font-size: 34px;
  line-height: 1;
}

span {
  margin-top: 5px;
  color: var(--zk-muted);
  font-size: 13px;
}
</style>
