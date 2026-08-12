<template>
  <div class="page ai-consult-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">AI咨询</h1>
        <div class="page-subtitle">工程师分析 · 已生成报告检索 · 可追溯依据</div>
      </div>
      <div class="page-actions">
        <el-tag type="info">本地分析</el-tag>
        <el-button :icon="Refresh" @click="resetCurrent">刷新</el-button>
      </div>
    </div>

    <div class="consult-shell">
      <aside class="history-panel panel">
        <div class="panel-head">
          <h3>咨询记录</h3>
          <el-button type="primary" :icon="Plus" @click="newSession">新会话</el-button>
        </div>
        <el-scrollbar class="history-list">
          <el-empty v-if="!sessions.length" description="暂无咨询记录" />
          <div
            v-for="session in sessions"
            v-else
            :key="session.id"
            class="history-item"
            :class="{ active: session.id === activeSessionId }"
            @click="activeSessionId = session.id"
          >
            <button class="history-content">
              <strong>{{ session.title }}</strong>
              <span>{{ formatTime(session.updatedAt) }}</span>
            </button>
            <el-button class="history-delete" link type="danger" @click.stop="deleteSession(session)">删除</el-button>
          </div>
        </el-scrollbar>
      </aside>

      <section class="chat-panel panel">
        <div class="chat-head">
          <div>
            <h3>AI能效顾问</h3>
            <p>回答将优先检索已生成体检报告，可结合报告中的对象、能耗、异常、结论和项目建议。</p>
          </div>
        </div>

        <el-scrollbar ref="scrollbarRef" class="message-area">
          <div v-if="!messages.length" class="empty-state">
            <h2>选择一个问题开始分析</h2>
            <div class="question-grid">
              <button v-for="item in suggestions" :key="item" @click="askSuggestion(item)">{{ item }}</button>
            </div>
          </div>

          <div v-for="message in messages" :key="message.id" class="message-block" :class="message.role">
            <div class="bubble">
              <div v-if="message.loading" class="thinking-state">
                <span class="thinking-dot"></span>
                <span class="thinking-dot"></span>
                <span class="thinking-dot"></span>
                <strong>{{ message.content }}</strong>
              </div>
              <div v-else-if="message.role === 'assistant'" class="markdown-body" v-html="renderMarkdown(message.content)"></div>
              <div v-else class="message-text">{{ message.content }}</div>

              <template v-if="!message.typing && message.result?.sources?.length">
                <div class="source-panel" aria-label="引用报告">
                  <strong>引用报告</strong>
                  <div v-for="source in message.result.sources" :key="source.reportId" class="source-item">
                    <button type="button" class="source-link" @click="openReport(source)">
                      <span>{{ source.reportName }}</span>
                      <small>{{ source.objectName || '未识别对象' }} · {{ source.generatedDate || source.reportNo }}</small>
                    </button>
                  </div>
                </div>
              </template>

              <template v-if="!message.typing && message.result?.rows?.length">
                <el-table :data="paginatedRows(message)" border stripe size="small" class="result-table">
                  <el-table-column v-for="column in message.result.columns" :key="column" :prop="column" :label="column" min-width="140" />
                </el-table>
                <div v-if="message.result.rows.length > TABLE_PAGE_SIZE" class="table-pagination">
                  <el-pagination
                    background
                    small
                    layout="prev, pager, next, total"
                    :page-size="TABLE_PAGE_SIZE"
                    :total="message.result.rows.length"
                    :current-page="message.tablePage || 1"
                    @current-change="setTablePage(message, $event)"
                  />
                </div>
              </template>
              <div v-if="message.role === 'assistant' && !message.loading && !message.typing && message.result" class="feedback-actions">
                <el-button size="small" text :type="message.feedbackType === 'HELPFUL' ? 'success' : 'default'" @click="submitFeedback(message, 'HELPFUL')">👍 有帮助</el-button>
                <el-button size="small" text :type="message.feedbackType === 'NOT_HELPFUL' ? 'danger' : 'default'" @click="submitFeedback(message, 'NOT_HELPFUL')">👎 没帮助</el-button>
              </div>
            </div>
          </div>
        </el-scrollbar>

        <div class="input-bar">
          <el-input
            v-model="question"
            type="textarea"
            :rows="3"
            maxlength="800"
            show-word-limit
            resize="none"
            placeholder="请输入需要分析的问题"
            @keydown.enter.exact.prevent="send"
          />
          <el-button type="primary" :icon="Promotion" :loading="loading" @click="send">发送</el-button>
        </div>
        <div class="ai-disclaimer" role="note">内容由AI生成，请仔细甄别</div>
      </section>
    </div>
    <el-dialog v-model="agreementVisible" title="用户协议与隐私政策" width="620px" :close-on-click-modal="false" :close-on-press-escape="false">
      <div class="agreement-copy">
        <p>AI 内容仅供参考，AI 可能出现错误。</p>
        <p>用户输入会提交至 AI 服务用于生成回答，问答内容可能被系统记录，并经过规则自动审核和人工复核。</p>
        <p>请勿提交登录密码、API Key、银行卡密码、验证码等高敏感认证信息。</p>
        <p class="agreement-note">本协议文本为项目通用演示版本，正式上线前须由运营方进行法律与合规审核。</p>
      </div>
      <el-checkbox v-model="agreementChecked">我已阅读并同意《用户协议》和《隐私政策》</el-checkbox>
      <template #footer>
        <el-button @click="agreementVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!agreementChecked" :loading="agreementLoading" @click="acceptAgreement">同意并继续</el-button>
      </template>
    </el-dialog>
    <el-dialog v-model="sensitiveVisible" title="内容安全提示" width="440px">
      <el-alert type="warning" :closable="false" title="内容包含敏感信息，请修改后重新提交" />
      <div v-if="sensitiveCategories.length" class="sensitive-categories">
        <span>敏感类别：</span>
        <el-tag v-for="category in sensitiveCategories" :key="category" type="warning">{{ category }}</el-tag>
      </div>
      <template #footer>
        <el-button type="primary" @click="sensitiveVisible = false">返回修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Promotion, Refresh } from '@element-plus/icons-vue'
import MarkdownIt from 'markdown-it'
import DOMPurify from 'dompurify'
import { api } from '@/services/api'

type ReportSource = {
  reportId: string | number
  reportNo?: string
  reportName: string
  objectName?: string
  generatedDate?: string
}

type AiResult = {
  answer: string
  columns: string[]
  rows: Record<string, any>[]
  rowCount: number
  limited: boolean
  elapsedMs: number
  sources?: ReportSource[]
  userMessageId?: string | number
  assistantMessageId?: string | number
}

type Message = {
  id: string | number
  role: 'user' | 'assistant'
  content: string
  loading?: boolean
  typing?: boolean
  tablePage?: number
  result?: AiResult
  feedbackType?: string
}

type Session = {
  id: string | number
  title: string
  updatedAt: number | string
  messages: Message[]
}

const TABLE_PAGE_SIZE = 10
const question = ref('')
const loading = ref(false)
const agreementVisible = ref(false)
const agreementChecked = ref(false)
const agreementLoading = ref(false)
const sensitiveVisible = ref(false)
const sensitiveCategories = ref<string[]>([])
const sessions = ref<Session[]>([])
const activeSessionId = ref<string | number>('')
const messages = ref<Message[]>([])
const scrollbarRef = ref()
const router = useRouter()
const markdown = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true
})

const suggestions = [
  '当前已经生成了哪些体检报告？',
  '宁波鄞州明州教学楼1号楼报告中的主要异常是什么？',
  '宁波北仑智谷科创园134号研发楼2026年1月到2026年7月之间的用水情况如何？',
  '对比最近几份报告，哪些对象最需要优先整改？'
]

const nowId = () => `${Date.now()}-${Math.random().toString(16).slice(2)}`

const currentSession = () => sessions.value.find((item) => item.id === activeSessionId.value)

const renderMarkdown = (value: string) => {
  return DOMPurify.sanitize(markdown.render(value || ''))
}

const paginatedRows = (message: Message) => {
  const rows = message.result?.rows || []
  const page = message.tablePage || 1
  const start = (page - 1) * TABLE_PAGE_SIZE
  return rows.slice(start, start + TABLE_PAGE_SIZE)
}

const setTablePage = (message: Message, page: number) => {
  message.tablePage = page
}

const sleep = (ms: number) => new Promise((resolve) => window.setTimeout(resolve, ms))

const typeAssistantMessage = async (assistantId: string | number, answer: string, result: AiResult) => {
  const text = answer || '已完成检索，请查看回答。'
  const index = messages.value.findIndex((item) => item.id === assistantId)
  if (index < 0) return
  messages.value[index] = {
    // Keep the temporary id while typing; replace it after the animation with
    // the persisted assistant message id returned by the backend.
    id: assistantId,
    role: 'assistant',
    content: '',
    loading: false,
    typing: true,
    tablePage: 1
  }
  const chunkSize = text.length > 360 ? 3 : text.length > 160 ? 2 : 1
  for (let i = 0; i < text.length; i += chunkSize) {
    const current = messages.value.find((item) => item.id === assistantId)
    if (!current) return
    current.content = text.slice(0, i + chunkSize)
    if (i % (chunkSize * 12) === 0) await scrollBottom()
    await sleep(18)
  }
  const current = messages.value.find((item) => item.id === assistantId)
  if (current) {
    current.id = result.assistantMessageId || assistantId
    current.content = text
    current.typing = false
    current.result = { ...result, columns: result.columns || [], rows: result.rows || [], sources: result.sources || [] }
  }
  await scrollBottom()
}

const openReport = (source: ReportSource) => {
  if (!source.reportId) return
  router.push({
    path: '/report-analysis/reports',
    query: {
      reportId: String(source.reportId)
    }
  })
}

const normalizeMessage = (message: Message): Message => ({
  ...message,
  result: message.result
    ? {
        ...message.result,
        columns: message.result.columns || [],
        rows: message.result.rows || [],
        sources: message.result.sources || []
      }
    : undefined
})

const loadSessions = async (preferredId: string | number = activeSessionId.value) => {
  const data = (await api.getAiSessions()) as Session[]
  sessions.value = (data || []).map((session) => ({
    ...session,
    messages: (session.messages || []).map(normalizeMessage)
  }))
  const selected = sessions.value.find((item) => String(item.id) === String(preferredId)) || sessions.value[0]
  activeSessionId.value = selected?.id || ''
  messages.value = selected ? [...(selected.messages || [])] : []
  await scrollBottom()
}

const newSession = async () => {
  const session = (await api.createAiSession()) as Session
  sessions.value = [session, ...sessions.value.filter((item) => String(item.id) !== String(session.id))]
  activeSessionId.value = session.id
  messages.value = []
}

const deleteSession = async (session: Session) => {
  await ElMessageBox.confirm('确认删除该咨询对话？删除后该会话记录将不可见。', '删除确认', { type: 'warning' })
  await api.deleteAiSession(session.id)
  ElMessage.success('对话已删除')
  await loadSessions(String(session.id) === String(activeSessionId.value) ? '' : activeSessionId.value)
}

const ensureSession = async () => {
  if (currentSession()) return currentSession()!
  await newSession()
  return currentSession()!
}

const scrollBottom = async () => {
  await nextTick()
  const wrap = scrollbarRef.value?.wrapRef
  if (wrap) {
    const target = wrap.scrollHeight
    scrollbarRef.value?.setScrollTop?.(target)
    wrap.scrollTop = target
  }
}

const send = async () => {
  const text = question.value.trim()
  if (!text || loading.value) return
  if (!(await ensureAgreement())) return
  const session = await ensureSession()
  question.value = ''
  const assistantId = nowId()
  messages.value.push({ id: nowId(), role: 'user', content: text })
  messages.value.push({ id: assistantId, role: 'assistant', content: '正在检索数据库及报告...', loading: true })
  await scrollBottom()
  loading.value = true
  try {
    const result = (await api.consultAi({ question: text, domain: 'all', sessionId: session.id })) as AiResult & { sessionId?: string | number; title?: string }
    await typeAssistantMessage(assistantId, result.answer || '已完成检索，请查看回答。', result)
    const targetSession = currentSession()
    if (targetSession) {
      targetSession.title = result.title || text.slice(0, 40)
      targetSession.updatedAt = Date.now()
      targetSession.messages = [...messages.value]
      sessions.value = [targetSession, ...sessions.value.filter((item) => String(item.id) !== String(targetSession.id))]
    }
    await scrollBottom()
  } catch (error: any) {
    const message = error?.message || 'AI咨询暂时不可用，请稍后重试。'
    if (error?.code === 'SENSITIVE_CONTENT' || error?.code === 'CONTENT_REVIEW_REQUIRED') {
      question.value = text
      sensitiveCategories.value = error?.payload?.categories || []
      sensitiveVisible.value = true
      messages.value = messages.value.filter((item) => item.id !== assistantId && item.content !== text)
      return
    }
    if (error?.code === 'AI_OUTPUT_BLOCKED' || error?.code === 'AI_OUTPUT_REVIEW_REQUIRED') {
      const index = messages.value.findIndex((item) => item.id === assistantId)
      if (index >= 0) messages.value[index] = { id: assistantId, role: 'assistant', content: error?.message || 'AI 输出未通过安全审核，原文未展示', loading: false }
      ElMessage.warning(error?.message || 'AI 输出未通过安全审核，原文未展示')
      return
    }
    const errorMessage: Message = {
      id: assistantId,
      role: 'assistant',
      content: `${message}\n\n建议问法：宁波鄞州明州教学楼1号楼报告中的主要异常是什么？`,
      loading: false,
      tablePage: 1
    }
    const index = messages.value.findIndex((item) => item.id === assistantId)
    if (index >= 0) messages.value[index] = errorMessage
    else messages.value.push(errorMessage)
    ElMessage.error(message)
  } finally {
    loading.value = false
    await scrollBottom()
  }
}

const askSuggestion = (text: string) => {
  question.value = text
  send()
}

const ensureAgreement = async () => {
  try {
    const status = (await api.getAiAgreementStatus()) as { accepted?: boolean }
    if (status.accepted) return true
    agreementChecked.value = false
    agreementVisible.value = true
    return false
  } catch (error: any) {
    agreementVisible.value = true
    return false
  }
}

const acceptAgreement = async () => {
  if (!agreementChecked.value) return
  agreementLoading.value = true
  try {
    await api.acceptAiAgreement()
    agreementVisible.value = false
    ElMessage.success('协议已确认')
  } catch (error: any) {
    ElMessage.error(error?.message || '协议确认失败')
  } finally {
    agreementLoading.value = false
  }
}

const submitFeedback = async (message: Message, type: string) => {
  const session = currentSession()
  if (!session) return
  let content = ''
  if (type === 'NOT_HELPFUL') {
    try {
      const result = await ElMessageBox.prompt('可选填写反馈意见', '回答反馈', { inputPlaceholder: '例如：建议与设备实际情况不符' })
      content = result.value || ''
    } catch { return }
  }
  try {
    await api.submitAiFeedback(message.id, { sessionId: session.id, feedbackType: type, feedbackContent: content })
    message.feedbackType = type
    ElMessage.success('反馈已保存')
  } catch (error: any) {
    ElMessage.error(error?.message || '反馈提交失败')
  }
}

const resetCurrent = () => {
  loadSessions(activeSessionId.value)
}

const formatTime = (value: number | string) => {
  if (!value) return ''
  return new Date(value).toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

watch(activeSessionId, () => {
  const session = currentSession()
  messages.value = session ? [...session.messages] : []
  scrollBottom()
})

onMounted(async () => {
  await loadSessions()
})
</script>

<style scoped>
.ai-consult-page {
  height: calc(100vh - 96px);
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.consult-shell {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 320px minmax(0, 1fr);
  gap: 16px;
}

.panel {
  background: #fff;
  border: 1px solid #e5ecf5;
  border-radius: 8px;
}

.history-panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
}

.panel-head,
.chat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 18px;
  border-bottom: 1px solid #e8eef6;
}

.panel-head h3,
.chat-head h3 {
  margin: 0;
  color: #17233d;
}

.chat-head p {
  margin: 6px 0 0;
  color: #71819a;
  font-weight: 600;
}

.history-list {
  flex: 1;
  min-height: 0;
  padding: 12px;
}

.history-item {
  width: 100%;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
  text-align: left;
  border: 1px solid transparent;
  background: transparent;
  border-radius: 8px;
  padding: 10px;
  cursor: pointer;
  color: #1f2f49;
}

.history-content {
  min-width: 0;
  padding: 2px;
  border: 0;
  background: transparent;
  text-align: left;
  color: inherit;
  cursor: pointer;
}

.history-item.active,
.history-item:hover {
  background: #eef6ff;
  border-color: #bfdbfe;
}

.history-item strong,
.history-item span {
  display: block;
}

.history-item span {
  margin-top: 6px;
  color: #7b8aa1;
  font-size: 12px;
}

.history-delete {
  opacity: 0;
}

.history-item:hover .history-delete,
.history-item.active .history-delete {
  opacity: 1;
}

.chat-panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
}

.message-area {
  flex: 1;
  min-height: 0;
  padding: 24px 20px;
}

.empty-state {
  min-height: 360px;
  display: grid;
  place-content: center;
  gap: 42px;
  text-align: center;
}

.empty-state h2 {
  margin: 0;
  color: #17233d;
  font-size: 22px;
}

.question-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(260px, 1fr));
  gap: 14px;
}

.question-grid button {
  min-height: 54px;
  border: 1px solid #dfe7f1;
  border-radius: 6px;
  background: #fff;
  color: #4a5c74;
  font-weight: 700;
  cursor: pointer;
  padding: 10px 12px;
  text-align: left;
  line-height: 1.45;
}

.question-grid button:hover {
  color: #0b64d8;
  border-color: #8ec5ff;
}

.message-block {
  display: flex;
  margin-bottom: 18px;
}

.message-block.user {
  justify-content: flex-end;
}

.bubble {
  max-width: min(920px, 88%);
  padding: 14px 16px;
  border-radius: 8px;
  background: #f5f8fc;
  color: #21304a;
  white-space: normal;
}

.feedback-actions {
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px solid #e7edf5;
}

.agreement-copy {
  color: #52657f;
  line-height: 1.7;
}

.agreement-note {
  color: #a66b00;
}

.sensitive-categories {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 16px;
}

.message-block.user .bubble {
  background: #0b7cff;
  color: #fff;
}

.message-block.user .message-text {
  white-space: pre-wrap;
}

.message-text {
  line-height: 1.7;
}

.markdown-body {
  line-height: 1.75;
}

.markdown-body :deep(p) {
  margin: 0 0 12px;
}

.markdown-body :deep(p:last-child) {
  margin-bottom: 0;
}

.markdown-body :deep(strong) {
  color: #15233d;
  font-weight: 800;
}

.markdown-body :deep(ul) {
  margin: 8px 0 12px 20px;
  padding: 0;
}

.markdown-body :deep(li) {
  margin: 4px 0;
}

.markdown-body :deep(h1),
.markdown-body :deep(h2),
.markdown-body :deep(h3) {
  margin: 4px 0 10px;
  color: #15233d;
  font-size: 18px;
}

.markdown-body :deep(code) {
  padding: 2px 5px;
  border-radius: 4px;
  background: #e8eef8;
  color: #0b64d8;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
}

.markdown-body :deep(pre) {
  margin: 10px 0;
  white-space: pre-wrap;
}

.thinking-state {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 28px;
  color: #4a5c74;
}

.thinking-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #0b7cff;
  animation: thinking-bounce 1s infinite ease-in-out;
}

.thinking-dot:nth-child(2) {
  animation-delay: 0.15s;
}

.thinking-dot:nth-child(3) {
  animation-delay: 0.3s;
}

@keyframes thinking-bounce {
  0%,
  80%,
  100% {
    transform: translateY(0);
    opacity: 0.35;
  }

  40% {
    transform: translateY(-5px);
    opacity: 1;
  }
}

.source-panel {
  margin-top: 14px;
  padding: 12px;
  border: 1px solid #dfe7f1;
  border-radius: 6px;
  background: #fff;
}

.source-panel > strong {
  display: block;
  margin-bottom: 8px;
  color: #17233d;
}

.source-item {
  display: grid;
  gap: 3px;
  padding: 8px 0;
  border-top: 1px solid #edf1f7;
}

.source-item:first-of-type {
  border-top: 0;
  padding-top: 0;
}

.source-link {
  width: 100%;
  display: grid;
  gap: 3px;
  padding: 4px 0;
  border: 0;
  background: transparent;
  text-align: left;
  cursor: pointer;
}

.source-link span {
  color: #21304a;
  font-weight: 700;
}

.source-link small {
  color: #71819a;
}

.source-link:hover span {
  color: #0b64d8;
  text-decoration: underline;
}

.result-table {
  margin-top: 14px;
  white-space: normal;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.input-bar {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 140px;
  gap: 12px;
  padding: 16px 18px;
  border-top: 1px solid #e8eef6;
}

.input-bar .el-button {
  height: 88px;
}

.ai-disclaimer {
  padding: 0 18px 12px;
  color: #8a97aa;
  font-size: 12px;
  line-height: 1.5;
  text-align: center;
}

@media (max-width: 1100px) {
  .consult-shell {
    grid-template-columns: 1fr;
  }

  .history-panel {
    min-height: 220px;
  }
}
</style>
