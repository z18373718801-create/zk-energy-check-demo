<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">项目转化状态</h1>
        <div class="page-subtitle">跟踪待沟通、已踏勘、已立项、已转化等阶段</div>
      </div>
      <el-button type="primary">更新状态</el-button>
    </div>

    <div class="panel panel-body">
      <div class="filter-bar">
        <el-input placeholder="项目名称 / 对象名称" clearable />
        <el-select v-model="activeStage" placeholder="转化阶段">
          <el-option label="全部" value="全部" />
          <el-option v-for="stage in stages" :key="stage" :label="stage" :value="stage" />
        </el-select>
        <el-select placeholder="优先级" clearable>
          <el-option label="高" value="高" />
          <el-option label="中" value="中" />
        </el-select>
        <el-date-picker type="daterange" start-placeholder="开始日期" end-placeholder="结束日期" />
        <div>
          <el-button type="primary">查询</el-button>
          <el-button>重置</el-button>
        </div>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard label="项目线索" :value="rows.length" unit="项" trend="+4" icon="Opportunity" color="#0b64d8" />
      <MetricCard label="待沟通" :value="countStage('待沟通')" unit="项" trend="需跟进" icon="ChatLineRound" color="#f59e0b" />
      <MetricCard label="已踏勘" :value="countStage('已踏勘')" unit="项" trend="+1" icon="Location" color="#20b486" />
      <MetricCard label="已立项" :value="countStage('已立项')" unit="项" trend="+1" icon="CircleCheck" color="#7c3aed" />
    </div>

    <div class="panel panel-body">
      <div class="section-head">
        <h3 class="panel-title">转化流程</h3>
        <span class="panel-subtitle">从 AI 建议到项目落地</span>
      </div>
      <div class="stage-flow">
        <div v-for="stage in stages" :key="stage" :class="{ active: activeStage === stage || activeStage === '全部' }">
          <strong>{{ countStage(stage) }}</strong>
          <span>{{ stage }}</span>
        </div>
      </div>
    </div>

    <div class="two-one-grid">
      <div class="panel panel-body table-card">
        <div class="section-head">
          <h3 class="panel-title">转化项目列表</h3>
          <el-button plain type="primary">批量更新</el-button>
        </div>
        <el-table :data="visibleFilteredRows" stripe border>
          <el-table-column prop="name" label="项目名称" min-width="260" />
          <el-table-column prop="objectName" label="关联对象" min-width="170" />
          <el-table-column prop="sourceAlert" label="来源异常" min-width="150" />
          <el-table-column prop="investment" label="投资级别" width="100" />
          <el-table-column prop="potential" label="节能潜力" width="100">
            <template #default="{ row }"><el-tag :type="row.potential === '高' ? 'success' : 'warning'">{{ row.potential }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="partner" label="推荐伙伴" width="110" />
          <el-table-column prop="mode" label="模式" width="100" />
          <el-table-column prop="status" label="当前阶段" width="110">
            <template #default="{ row }"><el-tag :type="row.status === '已立项' ? 'success' : row.status === '已踏勘' ? 'warning' : 'info'">{{ row.status }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" fixed="right" width="130">
            <template #default>
              <el-button link type="primary">跟进</el-button>
              <el-button link type="primary">记录</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <BaseChart title="转化阶段分布" :height="300" :option="stageOption" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import { api } from '@/services/api'

const rows = ref<any[]>([])
const stages = ['待沟通', '已踏勘', '已立项', '已转化']
const activeStage = ref('全部')

onMounted(async () => (rows.value = await api.getProjectSuggestions()))

const countStage = (stage: string) => rows.value.filter((item) => item.status === stage).length
const filteredRows = computed(() => (activeStage.value === '全部' ? rows.value : rows.value.filter((row) => row.status === activeStage.value)))
const visibleFilteredRows = computed(() => filteredRows.value.slice(0, 10))
const stageOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { bottom: 0 },
  series: [{ type: 'pie', radius: ['45%', '72%'], data: stages.map((stage) => ({ name: stage, value: Math.max(countStage(stage), stage === '已转化' ? 0 : 1) })) }]
}))
</script>

<style scoped>
.stage-flow {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.stage-flow div {
  position: relative;
  display: grid;
  justify-items: center;
  gap: 7px;
  padding: 16px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
  background: #f8fbff;
}

.stage-flow div.active {
  border-color: var(--zk-primary);
  background: var(--zk-primary-soft);
}

.stage-flow strong {
  color: #17325f;
  font-size: 28px;
}

.stage-flow span {
  color: #445670;
  font-size: 13px;
}

@media (max-width: 900px) {
  .stage-flow {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
