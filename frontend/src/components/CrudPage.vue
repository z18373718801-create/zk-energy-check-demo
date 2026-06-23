<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ title }}</h1>
        <div class="page-subtitle">{{ subtitle }}</div>
      </div>
      <div class="page-actions">
        <el-button :icon="Download">导出</el-button>
        <el-button type="primary" :icon="Plus" @click="dialogVisible = true">新增</el-button>
      </div>
    </div>

    <div class="panel panel-body">
      <div class="filter-bar">
        <el-input v-model="keyword" placeholder="请输入关键词" clearable />
        <el-select v-model="status" placeholder="状态/类型" clearable>
          <el-option label="在线/启用" value="在线" />
          <el-option label="离线/停用" value="离线" />
          <el-option label="待处理" value="待处理" />
        </el-select>
        <el-date-picker v-model="dateRange" type="daterange" range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期" />
        <el-select v-model="owner" placeholder="所属对象" clearable>
          <el-option label="宁波某职业学校" value="宁波某职业学校" />
          <el-option label="某工业园区" value="某工业园区" />
        </el-select>
        <div>
          <el-button type="primary" :icon="Search">查询</el-button>
          <el-button>重置</el-button>
        </div>
      </div>
    </div>

    <div class="metric-grid">
      <MetricCard v-for="metric in metrics" :key="metric.label" v-bind="metric" />
    </div>

    <div class="panel panel-body overview-strip">
      <div>
        <h3 class="panel-title">模块概览</h3>
        <div class="panel-subtitle">按当前列表数据自动生成状态、类型与业务进度摘要</div>
      </div>
      <div class="overview-items">
        <div v-for="item in overviewItems" :key="item.label">
          <span>{{ item.label }}</span>
          <strong>{{ item.value }}</strong>
          <el-progress :percentage="item.percent" :show-text="false" />
        </div>
      </div>
    </div>

    <div class="panel panel-body">
      <div class="section-head">
        <h3 class="panel-title">数据明细</h3>
        <el-button plain type="primary">批量操作</el-button>
      </div>
      <el-table :data="pagedRows" stripe border>
        <el-table-column v-for="column in columns" :key="column.prop" :prop="column.prop" :label="column.label" :min-width="column.width || 120">
          <template #default="{ row }">
            <el-tag v-if="column.tag" :type="tagType(row[column.prop])">{{ row[column.prop] }}</el-tag>
            <span v-else>{{ formatValue(row[column.prop]) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="190">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">查看</el-button>
            <el-button link type="primary" @click="openDetail(row)">编辑</el-button>
            <el-button link type="danger">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination">
        <el-pagination v-model:current-page="currentPage" background layout="total, prev, pager, next" :total="rows.length" :page-size="pageSize" />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="`${title}详情`" width="620px">
      <el-form label-width="110px">
        <el-form-item v-for="column in columns.slice(0, 6)" :key="column.prop" :label="column.label">
          <el-input :model-value="formatValue(activeRow?.[column.prop])" placeholder="静态原型字段" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="dialogVisible = false">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { Download, Plus, Search } from '@element-plus/icons-vue'
import { computed, ref } from 'vue'
import MetricCard from '@/components/MetricCard.vue'

const props = defineProps<{
  title: string
  subtitle: string
  rows: Record<string, any>[]
  columns: { prop: string; label: string; width?: number; tag?: boolean }[]
  metrics: { label: string; value: string | number; unit?: string; trend?: string; icon?: string; color?: string }[]
}>()

const keyword = ref('')
const status = ref('')
const owner = ref('')
const dateRange = ref('')
const dialogVisible = ref(false)
const activeRow = ref<Record<string, any>>()
const currentPage = ref(1)
const pageSize = 10

const pagedRows = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return props.rows.slice(start, start + pageSize)
})

const overviewItems = computed(() => {
  const total = Math.max(props.rows.length, 1)
  const statusKey = props.columns.find((column) => ['status', 'stage', 'grade', 'type'].includes(column.prop))?.prop
  const source = statusKey ? props.rows.map((row) => String(row[statusKey] ?? '其他')) : []
  const counts = source.reduce<Record<string, number>>((acc, item) => {
    acc[item] = (acc[item] || 0) + 1
    return acc
  }, {})
  const items = Object.entries(counts)
    .slice(0, 4)
    .map(([label, value]) => ({ label, value, percent: Math.round((value / total) * 100) }))
  return items.length ? items : [{ label: '记录数', value: props.rows.length, percent: 100 }]
})

const openDetail = (row: Record<string, any>) => {
  activeRow.value = row
  dialogVisible.value = true
}

const formatValue = (value: unknown) => {
  if (Array.isArray(value)) return value.join('、')
  if (typeof value === 'boolean') return value ? '是' : '否'
  return value ?? ''
}

const tagType = (value: unknown) => {
  if (['在线', '启用', '已完成', '可下载', 'A', 'B'].includes(String(value))) return 'success'
  if (['离线', '严重', 'D', 'E'].includes(String(value))) return 'danger'
  if (['待复核', '未处理', '中等', 'C'].includes(String(value))) return 'warning'
  return 'info'
}
</script>

<style scoped>
.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.page-actions {
  display: flex;
  gap: 10px;
}

.overview-strip {
  display: grid;
  grid-template-columns: 260px 1fr;
  gap: 18px;
  align-items: center;
}

.overview-items {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.overview-items div {
  display: grid;
  gap: 8px;
}

.overview-items span {
  color: var(--zk-muted);
  font-size: 12px;
}

.overview-items strong {
  color: #17325f;
  font-size: 20px;
}

@media (max-width: 900px) {
  .overview-strip,
  .overview-items {
    grid-template-columns: 1fr;
  }
}
</style>
