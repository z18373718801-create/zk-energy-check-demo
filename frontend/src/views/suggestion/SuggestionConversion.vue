<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">项目转化状态</h1>
        <div class="page-subtitle">跟踪待沟通、已踏勘、已立项、已转化等阶段</div>
      </div>
      <el-button type="primary" @click="batchUpdate">更新状态</el-button>
    </div>

    <div class="panel panel-body">
      <div class="filter-bar">
        <el-input v-model="keyword" placeholder="项目名称 / 对象名称" clearable />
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
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </div>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard label="项目线索" :value="rows.length" unit="项" trend="实时统计" icon="Opportunity" color="#0b64d8" />
      <MetricCard label="待沟通" :value="countStage('待沟通')" unit="项" trend="动态计算" icon="ChatLineRound" color="#f59e0b" />
      <MetricCard label="已踏勘" :value="countStage('已踏勘')" unit="项" trend="实时统计" icon="Location" color="#20b486" />
      <MetricCard label="已立项" :value="countStage('已立项')" unit="项" trend="实时统计" icon="CircleCheck" color="#7c3aed" />
    </div>

    <div class="panel panel-body">
      <div class="section-head">
        <h3 class="panel-title">转化流程</h3>
        <span class="panel-subtitle">从诊断建议到项目落地</span>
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
          <el-button plain type="primary" @click="batchUpdate">批量更新</el-button>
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
            <template #default="{ row }">
              <el-button link type="primary" @click="follow(row)">跟进</el-button>
              <el-button link type="primary" @click="viewRecords(row)">记录</el-button>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import { api } from '@/services/api'

const rows = ref<any[]>([])
const stages = ['待沟通', '已踏勘', '已立项', '已转化']
const activeStage = ref('全部')
const keyword = ref('')

const load = async () => {
  rows.value = await api.getProjectSuggestions()
}

onMounted(load)

const countStage = (stage: string) => rows.value.filter((item) => item.status === stage).length
const filteredRows = computed(() =>
  rows.value.filter((row) => {
    if (activeStage.value !== '全部' && row.status !== activeStage.value) return false
    if (keyword.value && !`${row.name || ''}${row.objectName || ''}`.includes(keyword.value)) return false
    return true
  })
)
const visibleFilteredRows = computed(() => filteredRows.value.slice(0, 10))
const stageOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { bottom: 0 },
  series: [{ type: 'pie', radius: ['45%', '72%'], data: stages.map((stage) => ({ name: stage, value: countStage(stage) })) }]
}))

const nextStatus = (status: string) => {
  if (status === '待沟通') return '已踏勘'
  if (status === '已踏勘') return '已立项'
  if (status === '已立项') return '已转化'
  return '已转化'
}

const follow = async (row: any) => {
  const status = nextStatus(row.status)
  await api.addProjectFollowup(row.id, {
    stage: status,
    content: `项目${row.name}已推进至${status}。`,
    nextAction: status === '已转化' ? '跟进项目交付和节能量核算' : '继续推进客户确认'
  })
  ElMessage.success(`已更新为${status}`)
  await load()
}

const batchUpdate = async () => {
  const targets = filteredRows.value.slice(0, 5)
  for (const row of targets) {
    await api.updateProjectStatus(row.id, nextStatus(row.status))
  }
  ElMessage.success(`已批量更新 ${targets.length} 条项目状态`)
  await load()
}

const handleSearch = () => {
  ElMessage.success(`已筛选出 ${filteredRows.value.length} 个项目`)
}

const resetFilters = () => {
  keyword.value = ''
  activeStage.value = '全部'
}

const viewRecords = async (row: any) => {
  const records: any[] = await api.getProjectFollowups(row.id)
  await ElMessageBox.alert(records.map((item) => `${item.followupAt || ''} ${item.stage || ''}：${item.content}`).join('\n') || '暂无跟进记录', row.name, {
    confirmButtonText: '知道了'
  })
}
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
