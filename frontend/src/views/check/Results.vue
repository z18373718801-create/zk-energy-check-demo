<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">体检结果</h1>
        <div class="page-subtitle">展示数据质量、体检评分、等级、异常摘要和推荐处方</div>
      </div>
      <div class="page-actions">
        <el-button>导出结果</el-button>
        <el-button type="primary" @click="$router.push('/reports/building')">生成报告</el-button>
      </div>
    </div>

    <div class="panel panel-body">
      <div class="filter-bar">
        <el-input placeholder="体检任务 / 对象名称" clearable />
        <el-select placeholder="对象类型" clearable>
          <el-option label="建筑" value="building" />
          <el-option label="企业" value="enterprise" />
        </el-select>
        <el-select placeholder="体检等级" clearable>
          <el-option label="A" value="A" />
          <el-option label="B" value="B" />
          <el-option label="C" value="C" />
          <el-option label="D" value="D" />
        </el-select>
        <el-date-picker type="daterange" start-placeholder="开始日期" end-placeholder="结束日期" />
        <div>
          <el-button type="primary">查询</el-button>
          <el-button>重置</el-button>
        </div>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard label="体检任务" :value="rows.length" unit="个" trend="+3" icon="FirstAidKit" color="#0b64d8" />
      <MetricCard label="平均评分" :value="avgScore" unit="分" trend="较上期 +4" icon="Medal" color="#20b486" />
      <MetricCard label="异常问题" value="23" unit="项" trend="待处理 12" icon="Warning" color="#f59e0b" />
      <MetricCard label="推荐项目" value="4" unit="项" trend="已立项 1" icon="Opportunity" color="#7c3aed" />
    </div>

    <div class="result-dashboard">
      <div class="panel panel-body score-panel">
        <h3 class="panel-title">能效体检评分</h3>
        <ScoreRing :score="activeTask?.score || 78" :color="scoreColor" />
        <div class="score-meta">
          <strong>{{ activeTask?.objectName || '第一教学楼' }}</strong>
          <span>等级 {{ activeTask?.grade || 'C' }} · 数据质量 {{ activeTask?.qualityGrade || 'B' }}</span>
        </div>
      </div>
      <BaseChart title="月度体检评分趋势" :height="250" :option="scoreTrendOption" />
      <BaseChart title="异常类型分布" :height="250" :option="alertOption" />
    </div>

    <div class="two-one-grid">
      <div class="panel panel-body table-card">
        <div class="section-head">
          <h3 class="panel-title">体检结果列表</h3>
          <el-button plain type="primary">批量生成报告</el-button>
        </div>
        <el-table :data="visibleRows" stripe border>
          <el-table-column prop="name" label="体检任务" min-width="230" />
          <el-table-column prop="objectName" label="体检对象" min-width="170" />
          <el-table-column prop="qualityGrade" label="数据质量" width="100">
            <template #default="{ row }"><el-tag type="success">{{ row.qualityGrade }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="score" label="评分" width="90" />
          <el-table-column prop="grade" label="等级" width="90">
            <template #default="{ row }"><el-tag :type="row.grade === 'D' ? 'danger' : row.grade === 'C' ? 'warning' : 'success'">{{ row.grade }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="120">
            <template #default="{ row }"><el-tag :type="row.status === '已完成' ? 'success' : 'warning'">{{ row.status }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" fixed="right" width="160">
            <template #default="{ row }">
              <el-button link type="primary" @click="activeTask = row">查看</el-button>
              <el-button link type="primary">报告</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="panel panel-body prescription-panel">
        <h3 class="panel-title">异常摘要与处方</h3>
        <div v-for="item in prescriptions" :key="item.title" class="prescription-item">
          <el-icon><component :is="item.icon" /></el-icon>
          <div>
            <strong>{{ item.title }}</strong>
            <span>{{ item.desc }}</span>
          </div>
          <el-tag :type="item.level === '高' ? 'danger' : item.level === '中' ? 'warning' : 'success'">{{ item.level }}</el-tag>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import ScoreRing from '@/components/ScoreRing.vue'
import { api } from '@/services/api'

const rows = ref<any[]>([])
const activeTask = ref<any>()

onMounted(async () => {
  rows.value = await api.getCheckTasks()
  activeTask.value = rows.value[0]
})

const avgScore = computed(() => Math.round(rows.value.reduce((sum, row) => sum + Number(row.score || 0), 0) / Math.max(rows.value.length, 1)))
const scoreColor = computed(() => (activeTask.value?.grade === 'D' ? '#ef4444' : activeTask.value?.grade === 'C' ? '#f59e0b' : '#20b486'))
const visibleRows = computed(() => rows.value.slice(0, 10))

const scoreTrendOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 42, right: 20, top: 30, bottom: 28 },
  xAxis: { type: 'category', data: ['1月', '2月', '3月', '4月', '5月', '6月'] },
  yAxis: { type: 'value', min: 50, max: 100 },
  series: [{ type: 'line', smooth: true, areaStyle: { opacity: 0.08 }, data: [72, 74, 76, 75, 78, activeTask.value?.score || 78], color: '#0b64d8' }]
}))

const alertOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 8, top: 'center', orient: 'vertical' },
  series: [{ type: 'pie', radius: ['42%', '70%'], center: ['35%', '50%'], label: { show: false }, labelLine: { show: false }, data: [{ name: '用电异常', value: 10 }, { name: '用水异常', value: 6 }, { name: '设备异常', value: 4 }, { name: '运行异常', value: 3 }] }]
}))

const prescriptions = [
  { icon: 'Moon', title: '夜间用电偏高', desc: '建议核查空调、照明和待机设备非工作时段运行。', level: '中' },
  { icon: 'Watermelon', title: '夜间最小流量异常', desc: '建议排查水管网暗漏并补充重点水表。', level: '高' },
  { icon: 'Cpu', title: '设备连续运行过长', desc: '建议优化启停策略并设置运行告警。', level: '中' },
  { icon: 'Opportunity', title: '节能项目建议', desc: '优先推进空调策略优化和照明分区控制。', level: '低' }
]
</script>

<style scoped>
.page-actions {
  display: flex;
  gap: 10px;
}

.result-dashboard {
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr) minmax(0, 1fr);
  gap: 16px;
}

.score-panel {
  display: grid;
  justify-items: center;
  align-content: center;
  gap: 18px;
  text-align: center;
}

.score-meta {
  display: grid;
  gap: 6px;
}

.score-meta span,
.prescription-item span {
  color: var(--zk-muted);
  font-size: 13px;
}

.prescription-panel {
  display: grid;
  gap: 13px;
}

.prescription-item {
  display: grid;
  grid-template-columns: 34px 1fr auto;
  gap: 12px;
  align-items: center;
  padding: 12px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
  background: #f8fbff;
}

.prescription-item .el-icon {
  color: var(--zk-primary);
  font-size: 22px;
}

.prescription-item div {
  display: grid;
  gap: 4px;
}

@media (max-width: 1180px) {
  .result-dashboard {
    grid-template-columns: 1fr;
  }
}
</style>
