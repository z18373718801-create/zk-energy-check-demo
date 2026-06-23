<template>
  <div class="page report-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ title }}</h1>
      </div>
      <div class="report-actions">
        <el-button type="primary" :icon="FullScreen">在线预览</el-button>
        <el-button :icon="Edit">编辑结论</el-button>
        <el-button :icon="Document">导出 PDF</el-button>
        <el-button :icon="Download">下载报告</el-button>
      </div>
    </div>

    <div class="report-workbench">
      <div class="report-left">
        <div class="panel panel-body filter-panel">
          <h3 class="panel-title">筛选条件</h3>
          <el-form label-position="top">
            <el-form-item label="客户名称">
              <el-input v-model="keyword" placeholder="请输入客户名称" :suffix-icon="Search" />
            </el-form-item>
            <el-form-item label="报告类型">
              <el-select v-model="selectedType" placeholder="全部类型">
                <el-option label="全部类型" value="全部类型" />
                <el-option label="建筑体检报告" value="建筑体检报告" />
                <el-option label="企业体检报告" value="企业体检报告" />
                <el-option label="月度能源简报" value="月度能源简报" />
              </el-select>
            </el-form-item>
            <el-form-item label="体检日期">
              <el-date-picker v-model="dateRange" type="daterange" start-placeholder="开始日期" end-placeholder="结束日期" />
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="status" placeholder="全部状态">
                <el-option label="全部状态" value="全部状态" />
                <el-option label="已完成" value="可下载" />
                <el-option label="处理中" value="待复核" />
              </el-select>
            </el-form-item>
            <div class="filter-buttons">
              <el-button>重置</el-button>
              <el-button type="primary">查询</el-button>
            </div>
          </el-form>
        </div>

        <div class="panel panel-body report-list">
          <h3 class="panel-title">报告列表（共 {{ filtered.length }} 份）</h3>
          <div v-for="report in pagedReports" :key="report.id" class="report-row" :class="{ active: active?.id === report.id }" @click="active = report">
            <strong>{{ report.name }} v1.0</strong>
            <span>{{ report.objectName }}</span>
            <small>{{ report.createdAt }}</small>
            <el-tag :type="report.status === '可下载' ? 'success' : 'warning'">{{ report.status === '可下载' ? '已完成' : '处理中' }}</el-tag>
          </div>
          <el-pagination v-model:current-page="currentPage" small background layout="prev, pager, next" :total="filtered.length" :page-size="pageSize" />
        </div>
      </div>

      <div class="panel panel-body report-preview">
        <div class="section-head">
          <h3 class="panel-title">报告预览</h3>
          <el-button link :icon="FullScreen">全屏</el-button>
        </div>
        <div class="report-paper">
          <div class="report-logo">
            <span><el-icon><Lightning /></el-icon></span>
            <strong>振坤科技</strong>
            <small>ZHENKUN TECHNOLOGY</small>
          </div>
          <div class="report-no">报告编号：{{ active?.reportNo || 'ZK-20250515-001' }}</div>
          <h2>{{ title }}</h2>
          <h3>{{ active?.objectName || '振坤智慧产业园 A区' }}</h3>
          <div class="paper-hero"></div>
          <dl>
            <dt>体检日期：</dt><dd>2025-05-15</dd>
            <dt>报告版本：</dt><dd>v1.0</dd>
            <dt>编制单位：</dt><dd>振坤科技</dd>
            <dt>编制工程师：</dt><dd>{{ active?.engineer || '张工' }}</dd>
          </dl>
          <p>{{ active?.conclusion || '让每一栋建筑都更高效、更低碳' }}</p>
        </div>
        <div class="thumb-list">
          <div v-for="item in activeSections.slice(0, 5)" :key="item" class="thumb">{{ item }}</div>
        </div>
      </div>

      <div class="report-right">
        <div class="panel panel-body">
          <h3 class="panel-title">报告属性</h3>
          <div class="property-list">
            <span>客户名称</span><strong>振坤科技有限公司</strong>
            <span>工程师</span><strong>{{ active?.engineer || '张工' }}</strong>
            <span>体检日期</span><strong>2025-05-15</strong>
            <span>版本号</span><strong>v1.0</strong>
            <span>Logo</span><strong class="mini-logo"><el-icon><Lightning /></el-icon>振坤科技</strong>
          </div>
        </div>
        <div class="panel panel-body">
          <h3 class="panel-title">报告结构</h3>
          <div class="section-list">
            <div v-for="(item, index) in activeSections" :key="item" :class="{ active: index === 0 }">
              <span>{{ index + 1 }}</span>{{ item }}
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { Document, Download, Edit, FullScreen, Lightning, Search } from '@element-plus/icons-vue'
import { api } from '@/services/api'

const props = defineProps<{ title: string; type: string }>()
const rows = ref<any[]>([])
const active = ref<any>()
const keyword = ref('')
const selectedType = ref('全部类型')
const status = ref('全部状态')
const dateRange = ref('')
const currentPage = ref(1)
const pageSize = 4

const reportSections = ['封面', '体检对象说明', '数据质量评价', '能源消费总览', '用电趋势分析', '用水趋势分析', '单位面积能耗分析', '夜间与周末异常分析', '异常问题清单', '建筑能效评分', '节能处方', '推荐项目', '后续服务建议']
const activeSections = computed(() => {
  const sections = Array.isArray(active.value?.sections) ? active.value.sections.map((item: any) => item.title).filter(Boolean) : []
  return sections.length ? sections : reportSections
})

onMounted(async () => {
  rows.value = await api.getReports()
  active.value = filtered.value[0] || rows.value[0]
})

const filtered = computed(() => {
  const targetType = props.type === '月度能源简报' ? selectedType.value : props.type
  return rows.value.filter((row) => {
    const typeOk = targetType === '全部类型' || row.type === targetType
    const statusOk = status.value === '全部状态' || row.status === status.value
    const keywordOk = !keyword.value || row.name.includes(keyword.value) || row.objectName.includes(keyword.value)
    return typeOk && statusOk && keywordOk
  })
})

const pagedReports = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filtered.value.slice(start, start + pageSize)
})

watch([filtered, currentPage], () => {
  const maxPage = Math.max(1, Math.ceil(filtered.value.length / pageSize))
  if (currentPage.value > maxPage) {
    currentPage.value = maxPage
    return
  }
  if (!filtered.value.some((row) => row.id === active.value?.id)) {
    active.value = pagedReports.value[0] || filtered.value[0] || rows.value[0]
  }
})

watch([keyword, selectedType, status], () => {
  currentPage.value = 1
})
</script>

<style scoped>
.report-actions {
  display: flex;
  gap: 10px;
}

.report-workbench {
  display: grid;
  grid-template-columns: 410px minmax(420px, 1fr) 250px;
  gap: 16px;
  align-items: start;
}

.report-left,
.report-right {
  display: grid;
  gap: 14px;
}

.filter-panel :deep(.el-form-item) {
  margin-bottom: 13px;
}

.filter-buttons {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

.report-list {
  display: grid;
  gap: 10px;
  align-content: start;
}

.report-row {
  position: relative;
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 5px 10px;
  padding: 12px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
  cursor: pointer;
}

.report-row.active {
  border-color: var(--zk-primary);
  background: var(--zk-primary-soft);
}

.report-row strong,
.report-row span,
.report-row small {
  grid-column: 1;
}

.report-row strong {
  color: #17325f;
  font-size: 13px;
}

.report-row span,
.report-row small {
  color: var(--zk-muted);
  font-size: 12px;
}

.report-row .el-tag {
  grid-column: 2;
  grid-row: 1 / span 2;
  align-self: center;
}

.report-list :deep(.el-pagination) {
  justify-content: center;
  margin-top: 4px;
}

.report-preview {
  min-height: 760px;
}

.report-paper {
  position: relative;
  min-height: 650px;
  padding: 44px 56px;
  border: 1px solid var(--zk-border);
  background: #fff;
  box-shadow: inset 0 0 0 1px #eef3fb;
  overflow: hidden;
  text-align: center;
}

.report-logo {
  position: absolute;
  left: 44px;
  top: 34px;
  display: grid;
  grid-template-columns: 34px auto;
  grid-template-rows: auto auto;
  gap: 0 8px;
  text-align: left;
}

.report-logo span {
  grid-row: span 2;
  display: grid;
  place-items: center;
  color: var(--zk-primary);
  font-size: 28px;
}

.report-logo strong {
  color: #0b3874;
  font-size: 20px;
}

.report-logo small {
  color: #5b6b83;
  font-size: 9px;
}

.report-no {
  position: absolute;
  right: 44px;
  top: 48px;
  color: #33445f;
  font-size: 12px;
}

.report-paper h2 {
  margin: 150px 0 10px;
  color: #0b3874;
  font-size: 34px;
}

.report-paper h3 {
  margin: 0;
  color: #17325f;
  font-size: 22px;
}

.paper-hero {
  width: calc(100% + 112px);
  height: 180px;
  margin: 70px -56px 36px;
  background:
    linear-gradient(160deg, transparent 0 45%, #fff 45% 54%, transparent 54%),
    linear-gradient(180deg, #b9defd, #eaf6ff 60%, #0b64d8 60%, #0b64d8 68%, #f7fbff 68%);
}

.report-paper dl {
  display: grid;
  grid-template-columns: auto auto;
  justify-content: center;
  gap: 8px 10px;
  color: #33445f;
  font-size: 13px;
  text-align: left;
}

.report-paper dt,
.report-paper dd {
  margin: 0;
}

.report-paper p {
  margin-top: 38px;
  color: #6b778c;
}

.thumb-list {
  display: flex;
  gap: 12px;
  justify-content: center;
  margin-top: 16px;
}

.thumb {
  width: 90px;
  height: 70px;
  display: grid;
  place-items: end center;
  padding: 8px;
  border: 1px solid var(--zk-border);
  border-radius: 6px;
  color: #17325f;
  font-size: 12px;
  background: linear-gradient(180deg, #fff, #edf6ff);
}

.property-list {
  display: grid;
  grid-template-columns: 76px 1fr;
  gap: 14px 12px;
  margin-top: 16px;
  color: var(--zk-muted);
  font-size: 13px;
}

.property-list strong {
  color: #17325f;
}

.mini-logo {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--zk-primary) !important;
}

.section-list {
  display: grid;
  gap: 8px;
  margin-top: 14px;
}

.section-list div {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px;
  border-radius: 6px;
  color: #33445f;
  font-size: 13px;
}

.section-list div.active {
  background: var(--zk-primary-soft);
  box-shadow: inset 0 0 0 1px var(--zk-primary);
}

.section-list span {
  width: 22px;
  height: 22px;
  display: grid;
  place-items: center;
  border: 1px solid var(--zk-border);
  border-radius: 5px;
  color: var(--zk-primary);
  background: #fff;
  font-size: 12px;
}

@media (max-width: 1300px) {
  .report-workbench {
    grid-template-columns: 360px 1fr;
  }

  .report-right {
    grid-column: 1 / -1;
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 900px) {
  .report-workbench,
  .report-right {
    grid-template-columns: 1fr;
  }
}
</style>
