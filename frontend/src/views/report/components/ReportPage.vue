<template>
  <div class="page report-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ title }}</h1>
        <div class="page-subtitle">统一管理体检报告，支持检索、预览、编辑结论和下载</div>
      </div>
      <div class="report-actions">
        <el-button :icon="Edit" :disabled="!active?.id" @click="editConclusion">编辑结论</el-button>
        <el-button :icon="Document" :disabled="!active?.id" @click="previewReport">打开 PDF</el-button>
        <el-button type="primary" :icon="Download" :disabled="!active?.id" @click="downloadReport">下载报告</el-button>
      </div>
    </div>

    <div class="report-workbench">
      <div class="panel panel-body report-list">
        <div class="section-head list-head">
          <div>
            <h3 class="panel-title">报告列表</h3>
            <div class="panel-subtitle">共 {{ filtered.length }} 份报告</div>
          </div>
        </div>
        <div class="report-filter">
          <el-input v-model="keyword" placeholder="请输入报告名称、对象名称、报告类型、编号等关键词" clearable :suffix-icon="Search" />
          <div>
            <el-button type="primary" @click="handleSearch">查询</el-button>
            <el-button @click="resetSearch">重置</el-button>
          </div>
        </div>
        <div class="report-rows">
          <div v-for="report in pagedReports" :key="report.id" class="report-row" :class="{ active: active?.id === report.id }" @click="setActive(report)">
            <strong>{{ report.name }}</strong>
            <span>{{ report.objectName || '未填写对象' }}</span>
            <small>{{ report.reportNo || '未生成编号' }} · {{ report.createdAt || '未生成日期' }}</small>
            <div class="row-tags">
              <el-tag>{{ report.type || '体检报告' }}</el-tag>
              <el-tag :type="report.status === '可下载' ? 'success' : 'warning'">{{ report.status === '可下载' ? '已完成' : '处理中' }}</el-tag>
            </div>
          </div>
        </div>
        <el-empty v-if="!filtered.length" description="暂无报告" />
        <el-pagination v-model:current-page="currentPage" small background layout="prev, pager, next" :total="filtered.length" :page-size="pageSize" />
      </div>

      <div class="panel panel-body report-preview">
        <div class="section-head">
          <div>
            <h3 class="panel-title">报告预览</h3>
            <div class="panel-subtitle">{{ active?.name || '请选择报告' }}</div>
          </div>
          <el-button link :icon="FullScreen" :disabled="!pdfUrl" @click="previewReport">全屏</el-button>
        </div>
        <div v-loading="pdfLoading" class="pdf-preview">
          <iframe v-if="pdfUrl" :src="pdfUrl" title="报告 PDF 预览"></iframe>
          <el-empty v-else description="请选择报告后预览 PDF" />
        </div>
      </div>

      <div class="panel panel-body report-ai-panel">
        <div class="section-head">
          <div>
            <h3 class="panel-title">报告 AI 问答</h3>
            <div class="panel-subtitle">回答仅基于当前报告内容</div>
          </div>
          <el-button link :disabled="!chatMessages.length || asking" @click="clearChat">清空当前会话</el-button>
        </div>
        <div class="chat-history">
          <div v-for="message in chatMessages" :key="message.id" class="chat-message" :class="message.role">
            <span>{{ message.role === 'user' ? '用户问题' : 'AI 回答' }}</span>
            <p>{{ message.content }}</p>
          </div>
          <el-empty v-if="!chatMessages.length" :description="active?.id ? '可针对当前报告提问' : '请选择报告后提问'" />
        </div>
        <div class="chat-input">
          <el-input
            v-model="question"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
            :disabled="!active?.id || asking"
            placeholder="请输入关于当前报告的问题"
            @keydown.enter.exact.prevent="sendQuestion"
          />
          <el-button type="primary" :loading="asking" :disabled="!canAsk" @click="sendQuestion">发送</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Document, Download, Edit, FullScreen, Search } from '@element-plus/icons-vue'
import { useRoute } from 'vue-router'
import { api } from '@/services/api'

const props = defineProps<{ title: string; type: string }>()
const route = useRoute()
const rows = ref<any[]>([])
const active = ref<any>()
const keyword = ref('')
const currentPage = ref(1)
const pdfUrl = ref('')
const pdfLoading = ref(false)
const pageSize = 8
type ChatMessage = { id: number; role: 'user' | 'assistant'; content: string }
const question = ref('')
const asking = ref(false)
const chatMessages = ref<ChatMessage[]>([])
const chatSessionVersion = ref(0)
const canAsk = computed(() => Boolean(active.value?.id && question.value.trim() && !asking.value))

onMounted(async () => {
  rows.value = await api.getReports()
  applyRouteKeyword()
  await setActive(findRouteReport() || filtered.value[0] || rows.value[0])
})

onBeforeUnmount(() => {
  revokePdfUrl()
})

const filtered = computed(() =>
  rows.value.filter((row) => {
    const typeOk = props.type === '全部类型' || row.type === props.type
    const keywordText = keyword.value.trim().toLowerCase()
    const searchText = `${row.name || ''}${row.objectName || ''}${row.reportNo || ''}${row.type || ''}${row.status || ''}${row.createdAt || ''}`.toLowerCase()
    return typeOk && (!keywordText || searchText.includes(keywordText))
  })
)

const pagedReports = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filtered.value.slice(start, start + pageSize)
})

watch(filtered, () => {
  const maxPage = Math.max(1, Math.ceil(filtered.value.length / pageSize))
  if (currentPage.value > maxPage) {
    currentPage.value = maxPage
    return
  }
  if (!filtered.value.some((row) => row.id === active.value?.id)) {
    setActive(pagedReports.value[0] || filtered.value[0] || rows.value[0])
  }
})

watch(keyword, () => {
  currentPage.value = 1
})

watch(
  () => [route.query.reportId, route.query.objectName, rows.value.length, props.type],
  async () => {
    applyRouteKeyword()
    const report = findRouteReport()
    if (report && report.id !== active.value?.id) await setActive(report)
  }
)

const applyRouteKeyword = () => {
  const objectName = String(route.query.objectName || '')
  if (objectName) keyword.value = objectName
}

const findRouteReport = () => {
  const reportId = Number(route.query.reportId || 0)
  const objectName = String(route.query.objectName || '')
  if (reportId) {
    const report = rows.value.find((row) => Number(row.id) === reportId && (props.type === '全部类型' || row.type === props.type))
    if (report) return report
  }
  if (objectName) {
    const report = rows.value.find((row) => row.objectName === objectName && (props.type === '全部类型' || row.type === props.type))
    if (report) return report
  }
  return undefined
}

const moveToReportPage = (report: any) => {
  const index = filtered.value.findIndex((row) => row.id === report.id)
  if (index >= 0) currentPage.value = Math.floor(index / pageSize) + 1
}

const revokePdfUrl = () => {
  if (pdfUrl.value) URL.revokeObjectURL(pdfUrl.value)
  pdfUrl.value = ''
}

const loadPdfPreview = async (reportId: number) => {
  pdfLoading.value = true
  revokePdfUrl()
  try {
    const blob = await api.getReportPdfBlob(reportId)
    pdfUrl.value = URL.createObjectURL(new Blob([blob], { type: 'application/pdf' }))
  } finally {
    pdfLoading.value = false
  }
}

const setActive = async (report: any) => {
  if (!report) {
    active.value = undefined
    revokePdfUrl()
    resetChatSession()
    return
  }
  moveToReportPage(report)
  if (Number(active.value?.id) !== Number(report.id)) resetChatSession()
  active.value = report
  try {
    active.value = { ...report, ...(await api.getReport(Number(report.id))) }
  } catch {
    active.value = report
  }
  await loadPdfPreview(Number(report.id))
}

const previewReport = () => {
  if (!pdfUrl.value) return
  window.open(pdfUrl.value, '_blank', 'noopener,noreferrer')
}

const editConclusion = async () => {
  if (!active.value?.id) return
  const result = await ElMessageBox.prompt('请输入报告结论', '编辑结论', {
    inputType: 'textarea',
    inputValue: active.value.conclusion || '',
    confirmButtonText: '保存',
    cancelButtonText: '取消'
  })
  await api.updateReportConclusion(Number(active.value.id), result.value)
  active.value.conclusion = result.value
  await loadPdfPreview(Number(active.value.id))
  ElMessage.success('报告结论已保存')
}

const downloadReport = async () => {
  if (!active.value?.id) return
  await api.downloadReport(Number(active.value.id), `${active.value.name || '体检报告'}.pdf`)
  ElMessage.success('报告已下载')
}

const clearChat = () => {
  chatMessages.value = []
  question.value = ''
}

const resetChatSession = () => {
  chatSessionVersion.value += 1
  chatMessages.value = []
  question.value = ''
  asking.value = false
}

const sendQuestion = async () => {
  if (!canAsk.value || !active.value?.id) return
  const text = question.value.trim()
  const reportId = Number(active.value.id)
  const sessionVersion = chatSessionVersion.value
  chatMessages.value.push({ id: Date.now(), role: 'user', content: text })
  question.value = ''
  asking.value = true
  try {
    const result: any = await api.askReport(reportId, text)
    if (Number(active.value?.id) !== reportId || chatSessionVersion.value !== sessionVersion) return
    chatMessages.value.push({ id: Date.now() + 1, role: 'assistant', content: result.answer || '当前报告中没有提供相关信息。' })
  } catch (error: any) {
    if (Number(active.value?.id) !== reportId || chatSessionVersion.value !== sessionVersion) return
    const message = error?.message || '报告 AI 问答请求失败'
    chatMessages.value.push({ id: Date.now() + 1, role: 'assistant', content: message })
    ElMessage.error(message)
  } finally {
    if (Number(active.value?.id) === reportId && chatSessionVersion.value === sessionVersion) {
      asking.value = false
    }
  }
}

const handleSearch = () => {
  ElMessage.success(`已筛选出 ${filtered.value.length} 份报告`)
}

const resetSearch = () => {
  keyword.value = ''
}
</script>

<style scoped>
.report-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.report-workbench {
  display: grid;
  grid-template-columns: 360px minmax(420px, 1fr) 360px;
  gap: 16px;
  align-items: start;
}

.report-list {
  min-height: 760px;
  display: grid;
  gap: 12px;
  align-content: start;
}

.list-head {
  align-items: flex-start;
}

.report-filter {
  display: grid;
  gap: 10px;
  padding-bottom: 12px;
  border-bottom: 1px solid #edf1f7;
}

.report-filter > div {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

.report-rows {
  display: grid;
  gap: 10px;
}

.report-row {
  display: grid;
  gap: 6px;
  padding: 13px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
  cursor: pointer;
  background: #fff;
}

.report-row.active {
  border-color: var(--zk-primary);
  background: var(--zk-primary-soft);
}

.report-row strong {
  color: #17325f;
  font-size: 14px;
  line-height: 1.45;
}

.report-row span,
.report-row small {
  color: var(--zk-muted);
  font-size: 12px;
}

.row-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 2px;
}

.report-list :deep(.el-pagination) {
  justify-content: center;
  margin-top: 4px;
}

.report-preview {
  min-height: 760px;
  display: grid;
  grid-template-rows: auto 1fr;
  gap: 12px;
}

.pdf-preview {
  min-height: 700px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
  overflow: hidden;
  background: #f6f8fb;
}

.pdf-preview iframe {
  width: 100%;
  height: 700px;
  display: block;
  border: 0;
  background: #fff;
}

.pdf-preview :deep(.el-empty) {
  height: 700px;
}

.report-ai-panel {
  min-height: 760px;
  display: grid;
  grid-template-rows: auto 1fr auto;
  gap: 12px;
}

.chat-history {
  min-height: 570px;
  max-height: 570px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 8px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
  background: #f6f8fb;
}

.chat-message {
  display: grid;
  gap: 5px;
  padding: 10px 12px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
  background: #fff;
}

.chat-message span {
  color: var(--zk-muted);
  font-size: 12px;
}

.chat-message p {
  margin: 0;
  white-space: pre-wrap;
  line-height: 1.6;
  color: #17325f;
  word-break: break-word;
}

.chat-message.user {
  border-color: var(--zk-primary);
  background: var(--zk-primary-soft);
}

.chat-input {
  display: grid;
  gap: 10px;
}

.chat-input :deep(.el-button) {
  justify-self: end;
}

@media (max-width: 1100px) {
  .report-workbench {
    grid-template-columns: 1fr;
  }

  .report-list,
  .report-preview,
  .pdf-preview,
  .pdf-preview iframe,
  .pdf-preview :deep(.el-empty) {
    min-height: 520px;
    height: 520px;
  }

  .report-ai-panel {
    min-height: 520px;
  }

  .chat-history {
    min-height: 320px;
    max-height: 420px;
  }
}
</style>
