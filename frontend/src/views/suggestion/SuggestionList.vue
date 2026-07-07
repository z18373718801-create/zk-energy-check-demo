<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">项目建议清单</h1>
        <div class="page-subtitle">将综合诊断发现的问题转化为可跟进的节能项目线索</div>
      </div>
      <el-button type="primary" @click="openFollowDialog()">新建转化跟进</el-button>
    </div>

    <div class="metric-grid">
      <MetricCard label="项目建议" :value="rows.length" unit="项" trend="实时统计" icon="Opportunity" color="#0b64d8" />
      <MetricCard label="高优先级" :value="highPriorityCount" unit="项" trend="实时统计" icon="Flag" color="#ef4444" />
      <MetricCard label="高潜力" :value="highPotentialCount" unit="项" trend="实时统计" icon="TrendCharts" color="#20b486" />
      <MetricCard label="已立项" :value="startedCount" unit="项" trend="实时统计" icon="CircleCheck" color="#7c3aed" />
    </div>

    <div class="two-one-grid">
      <div class="panel panel-body">
        <div class="section-head">
          <h3 class="panel-title">重点推荐项目</h3>
          <span class="panel-subtitle">按节能潜力与优先级排序</span>
        </div>
        <SuggestionCards :items="cardItems" />
      </div>
      <BaseChart title="项目潜力与优先级分布" :height="280" :option="projectPieOption" />
    </div>

    <div class="panel panel-body table-card">
      <div class="section-head">
        <div>
          <h3 class="panel-title">项目建议明细</h3>
          <div class="panel-subtitle">共 {{ filteredRows.length }} 条记录</div>
        </div>
      </div>
      <div class="suggestion-filter">
        <el-input v-model="keyword" placeholder="请输入项目名称、对象名称、项目类型、优先级、状态等关键词" clearable />
        <div>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </div>
      </div>
      <el-table :data="visibleRows" stripe border>
        <el-table-column prop="name" label="项目名称" min-width="260" />
        <el-table-column prop="sourceAlert" label="来源异常" min-width="150" />
        <el-table-column prop="objectName" label="项目对象" min-width="170" />
        <el-table-column prop="type" label="项目类型" min-width="150" />
        <el-table-column prop="investment" label="投资级别" width="100">
          <template #default="{ row }"><el-tag>{{ row.investment }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="potential" label="节能潜力" width="100">
          <template #default="{ row }"><el-tag :type="row.potential === '高' ? 'success' : 'warning'">{{ row.potential }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="estimatedSaving" label="预计节能" width="120">
          <template #default="{ row }">{{ formatSaving(row) }}</template>
        </el-table-column>
        <el-table-column prop="estimatedRate" label="节能率" width="90">
          <template #default="{ row }">{{ row.estimatedRate ?? 0 }}%</template>
        </el-table-column>
        <el-table-column prop="paybackPeriod" label="回收期" width="90">
          <template #default="{ row }">{{ row.paybackPeriod ?? 0 }}年</template>
        </el-table-column>
        <el-table-column prop="partner" label="推荐伙伴" width="110" />
        <el-table-column prop="mode" label="推荐模式" width="110" />
        <el-table-column prop="priority" label="优先级" width="90">
          <template #default="{ row }"><el-tag :type="row.priority === '高' ? 'danger' : 'warning'">{{ row.priority }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="status" label="当前状态" width="110">
          <template #default="{ row }"><el-tag :type="row.status === '已立项' ? 'success' : row.status === '已踏勘' ? 'warning' : 'info'">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="130">
          <template #default="{ row }">
            <el-button link type="primary" @click="viewDetail(row)">查看</el-button>
            <el-button link type="primary" @click="openFollowDialog(row)">跟进</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="followDialogVisible" title="新建转化跟进" width="560px">
      <el-form label-width="100px">
        <el-form-item label="项目">
          <el-select v-model="followForm.projectId" filterable placeholder="请选择项目">
            <el-option v-for="item in rows" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="推进阶段">
          <el-select v-model="followForm.stage">
            <el-option label="待沟通" value="待沟通" />
            <el-option label="已踏勘" value="已踏勘" />
            <el-option label="已立项" value="已立项" />
            <el-option label="已转化" value="已转化" />
          </el-select>
        </el-form-item>
        <el-form-item label="跟进内容"><el-input v-model="followForm.content" type="textarea" :rows="3" /></el-form-item>
        <el-form-item label="下一步"><el-input v-model="followForm.nextAction" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="followDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitFollow">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import SuggestionCards from '@/components/SuggestionCards.vue'
import { api } from '@/services/api'

const rows = ref<any[]>([])
const keyword = ref('')
const followDialogVisible = ref(false)
const followForm = ref({ projectId: undefined as number | undefined, stage: '已踏勘', content: '', nextAction: '' })

const load = async () => {
  rows.value = await api.getProjectSuggestions()
}

onMounted(load)

const highPriorityCount = computed(() => rows.value.filter((row) => row.priority === '高').length)
const highPotentialCount = computed(() => rows.value.filter((row) => row.potential === '高').length)
const startedCount = computed(() => rows.value.filter((row) => row.status === '已立项').length)
const filteredRows = computed(() => {
  const text = keyword.value.trim().toLowerCase()
  if (!text) return rows.value
  return rows.value.filter((row) =>
    [
      row.name,
      row.sourceAlert,
      row.objectName,
      row.type,
      row.investment,
      row.potential,
      row.estimatedSaving,
      row.estimatedRate,
      row.paybackPeriod,
      row.partner,
      row.mode,
      row.priority,
      row.status
    ]
      .map((item) => String(item ?? '').toLowerCase())
      .join(' ')
      .includes(text)
  )
})
const visibleRows = computed(() => filteredRows.value.slice(0, 10))

const cardItems = computed(() =>
  filteredRows.value.slice(0, 3).map((row, index) => ({
    name: row.type,
    desc: row.name,
    energy: formatSaving(row),
    rate: `${row.estimatedRate ?? 0}%`,
    payback: `${row.paybackPeriod ?? 0} 年`,
    icon: index === 1 ? 'Watermelon' : index === 2 ? 'Cpu' : 'Opportunity',
    color: index === 1 ? '#0ea5e9' : index === 2 ? '#7c3aed' : '#69bf3b'
  }))
)

const formatSaving = (row: any) => `${Number(row.estimatedSaving || 0).toLocaleString()} ${row.estimatedSavingUnit || 'kWh'}`

const projectPieOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 8, top: 'center', orient: 'vertical' },
  series: [
    {
      type: 'pie',
      radius: ['42%', '70%'],
      center: ['35%', '50%'],
      data: [
        { name: '高潜力/高优先', value: highPriorityCount.value },
        { name: '高潜力/中优先', value: Math.max(highPotentialCount.value - highPriorityCount.value, 0) },
        { name: '已踏勘', value: filteredRows.value.filter((row) => row.status === '已踏勘').length },
        { name: '已立项', value: startedCount.value }
      ]
    }
  ]
}))

const nextStatus = (status: string) => {
  if (status === '待沟通') return '已踏勘'
  if (status === '已踏勘') return '已立项'
  if (status === '已立项') return '已转化'
  return '已转化'
}

const openFollowDialog = (row?: any) => {
  const target = row || rows.value[0]
  if (!target?.id) {
    ElMessage.info('暂无可跟进项目')
    return
  }
  const stage = nextStatus(target.status)
  followForm.value = {
    projectId: Number(target.id),
    stage,
    content: `已跟进${target.name}，当前推进至${stage}阶段。`,
    nextAction: stage === '已转化' ? '进入项目实施与验收跟踪' : '继续确认客户时间与实施边界'
  }
  followDialogVisible.value = true
}

const submitFollow = async () => {
  if (!followForm.value.projectId) return
  await api.addProjectFollowup(followForm.value.projectId, {
    stage: followForm.value.stage,
    content: followForm.value.content,
    nextAction: followForm.value.nextAction
  })
  followDialogVisible.value = false
  ElMessage.success(`项目状态已更新为${followForm.value.stage}`)
  await load()
}

const viewDetail = async (row: any) => {
  const detail: any = await api.getProjectSuggestion(row.id)
  const followups: any[] = await api.getProjectFollowups(row.id)
  await ElMessageBox.alert(
    `项目对象：${detail.objectName || row.objectName || '--'}\n节能潜力：${detail.potential || row.potential || '--'}\n最近跟进：${followups[0]?.content || '暂无跟进记录'}`,
    detail.name || row.name,
    { confirmButtonText: '知道了' }
  )
}

const handleSearch = () => {
  ElMessage.success(`已筛选出 ${filteredRows.value.length} 条项目建议`)
}

const resetSearch = () => {
  keyword.value = ''
}
</script>

<style scoped>
.suggestion-filter {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
  padding: 14px 0 16px;
  border-top: 1px solid #edf1f7;
}

.suggestion-filter :deep(.el-input) {
  flex: 1 1 420px;
  max-width: 620px;
}

.suggestion-filter > div {
  flex: 0 0 auto;
  display: flex;
  gap: 10px;
}

@media (max-width: 720px) {
  .suggestion-filter :deep(.el-input),
  .suggestion-filter > div {
    width: 100%;
    max-width: none;
  }
}
</style>
