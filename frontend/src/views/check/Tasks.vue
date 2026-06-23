<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">体检任务</h1>
        <div class="page-subtitle">创建体检任务，选择对象和周期，运行规则诊断并生成结果</div>
      </div>
      <el-button type="primary" :icon="Plus" @click="dialogVisible = true">新建体检任务</el-button>
    </div>

    <div class="panel panel-body">
      <div class="filter-bar">
        <el-input placeholder="任务名称 / 体检对象" clearable />
        <el-select placeholder="对象类型" clearable>
          <el-option label="建筑" value="building" />
          <el-option label="企业" value="enterprise" />
        </el-select>
        <el-select placeholder="任务状态" clearable>
          <el-option label="已完成" value="已完成" />
          <el-option label="已生成报告" value="已生成报告" />
        </el-select>
        <el-date-picker type="daterange" start-placeholder="开始日期" end-placeholder="结束日期" />
        <div>
          <el-button type="primary">查询</el-button>
          <el-button>重置</el-button>
        </div>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard label="任务总数" :value="rows.length" unit="个" trend="+3" icon="FirstAidKit" color="#0b64d8" />
      <MetricCard label="已完成" :value="completedCount" unit="个" trend="+2" icon="CircleCheck" color="#20b486" />
      <MetricCard label="已生成报告" value="1" unit="个" trend="+1" icon="Document" color="#7c3aed" />
      <MetricCard label="平均评分" :value="avgScore" unit="分" trend="C-B区间" icon="Medal" color="#f59e0b" />
    </div>

    <div class="two-one-grid">
      <div class="panel panel-body">
        <h3 class="panel-title">体检流程</h3>
        <el-steps :active="4" finish-status="success" align-center>
          <el-step title="对象建档" description="客户/建筑/企业" />
          <el-step title="数据接入" description="设备/测点/导入" />
          <el-step title="质量检查" description="缺失/异常/单位" />
          <el-step title="AI体检" description="规则诊断与评分" />
          <el-step title="报告建议" description="报告与节能项目" />
        </el-steps>
      </div>
      <BaseChart title="任务评分等级分布" :height="190" :option="gradeOption" />
    </div>

    <div class="panel panel-body table-card">
      <div class="section-head">
        <h3 class="panel-title">体检任务列表</h3>
        <el-button plain type="primary">批量生成报告</el-button>
      </div>
      <el-table :data="visibleRows" stripe border>
        <el-table-column prop="name" label="任务名称" min-width="230" />
        <el-table-column prop="objectName" label="体检对象" min-width="170" />
        <el-table-column prop="objectType" label="对象类型" width="100">
          <template #default="{ row }"><el-tag>{{ row.objectType === 'building' ? '建筑' : '企业' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="startDate" label="开始日期" width="120" />
        <el-table-column prop="endDate" label="结束日期" width="120" />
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
        <el-table-column label="操作" fixed="right" width="230">
          <template #default="{ row }">
            <el-button link type="primary" :loading="runningId === row.id" @click="run(row.id)">运行诊断</el-button>
            <el-button link type="primary" @click="$router.push('/check/results')">查看结果</el-button>
            <el-button link type="primary">生成报告</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" title="新建体检任务" width="620px">
      <el-form label-width="110px">
        <el-form-item label="任务名称"><el-input model-value="园区办公楼2026年能效体检" /></el-form-item>
        <el-form-item label="体检对象"><el-select model-value="园区综合办公楼"><el-option label="园区综合办公楼" value="园区综合办公楼" /></el-select></el-form-item>
        <el-form-item label="体检周期"><el-date-picker type="daterange" start-placeholder="开始日期" end-placeholder="结束日期" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="dialogVisible = false">取消</el-button><el-button type="primary" @click="dialogVisible = false">创建</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import BaseChart from '@/components/BaseChart.vue'
import MetricCard from '@/components/MetricCard.vue'
import { api } from '@/services/api'

const rows = ref<any[]>([])
const runningId = ref<number>()
const dialogVisible = ref(false)

onMounted(async () => (rows.value = await api.getCheckTasks()))

const completedCount = computed(() => rows.value.filter((row) => row.status === '已完成').length)
const avgScore = computed(() => Math.round(rows.value.reduce((sum, row) => sum + Number(row.score || 0), 0) / Math.max(rows.value.length, 1)))
const visibleRows = computed(() => rows.value.slice(0, 10))

const gradeOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { right: 8, top: 'center', orient: 'vertical' },
  series: [{ type: 'pie', radius: ['45%', '72%'], center: ['36%', '50%'], label: { show: false }, labelLine: { show: false }, data: [{ name: 'A级', value: 1 }, { name: 'B级', value: 4 }, { name: 'C级', value: 6 }, { name: 'D级', value: 2 }] }]
}))

const run = async (id: number) => {
  runningId.value = id
  const result = await api.runCheckTask(id)
  rows.value = rows.value.map((row) => (row.id === id ? { ...row, ...result, status: result?.status || '已完成' } : row))
  runningId.value = undefined
  ElMessage.success('规则诊断已完成，已生成异常清单、评分和项目建议')
}
</script>
