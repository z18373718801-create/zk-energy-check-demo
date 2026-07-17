<template>
  <div class="suggestion-cards">
    <div v-for="item in items" :key="item.name" class="suggestion-card">
      <div class="suggestion-icon" :style="{ color: item.color, background: `${item.color}18` }">
        <el-icon><component :is="item.icon" /></el-icon>
      </div>
      <h4>{{ item.name }}</h4>
      <p>{{ item.desc }}</p>
      <div class="suggestion-stats">
        <span>
          <small>预计节能量</small>
          <strong>{{ item.energy }}</strong>
        </span>
        <span>
          <small>预计节能率</small>
          <strong>{{ item.rate }}</strong>
        </span>
        <span>
          <small>回收期</small>
          <strong>{{ item.payback }}</strong>
        </span>
      </div>
      <el-button plain type="primary" @click="showDetail(item)">查看详情</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ElMessageBox } from 'element-plus'

defineProps<{
  items: {
    name: string
    desc: string
    energy: string
    rate: string
    payback: string
    icon: string
    color: string
  }[]
}>()

const showDetail = (item: { name: string; desc: string; energy: string; rate: string; payback: string }) => {
  ElMessageBox.alert(
    `项目说明：${item.desc}\n预计节能量：${item.energy}\n预计节能率：${item.rate}\n回收期：${item.payback}`,
    item.name,
    { confirmButtonText: '知道了' }
  )
}
</script>

<style scoped>
.suggestion-cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 14px;
}

.suggestion-card {
  display: grid;
  grid-template-rows: auto auto minmax(64px, auto) auto auto;
  gap: 10px;
  min-width: 0;
  padding: 18px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
  background: #fff;
}

.suggestion-icon {
  width: 50px;
  height: 50px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  font-size: 25px;
}

h4 {
  margin: 0;
  color: #17325f;
  font-size: 16px;
  line-height: 1.35;
  overflow-wrap: anywhere;
}

p {
  min-height: 42px;
  margin: 0;
  color: var(--zk-muted);
  font-size: 13px;
  line-height: 1.6;
}

.suggestion-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  align-self: end;
  border-top: 1px solid var(--zk-border);
  border-bottom: 1px solid var(--zk-border);
}

.suggestion-card :deep(.el-button) {
  width: 100%;
  align-self: end;
}

.suggestion-stats span {
  padding: 10px 6px;
  text-align: center;
}

.suggestion-stats span + span {
  border-left: 1px solid var(--zk-border);
}

small,
strong {
  display: block;
}

small {
  color: var(--zk-muted);
  font-size: 11px;
}

strong {
  margin-top: 5px;
  color: #17325f;
  font-size: 14px;
  overflow-wrap: anywhere;
}

@media (max-width: 1100px) {
  .suggestion-cards {
    grid-template-columns: 1fr;
  }
}
</style>
