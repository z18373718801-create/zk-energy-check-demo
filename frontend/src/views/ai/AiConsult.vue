<template>
  <div class="page ai-consult-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">AI咨询</h1>
        <div class="page-subtitle">工程师分析 · 全系统数据 · 可追溯依据</div>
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
          <button
            v-for="session in sessions"
            v-else
            :key="session.id"
            class="history-item"
            :class="{ active: session.id === activeSessionId }"
            @click="activeSessionId = session.id"
          >
            <strong>{{ session.title }}</strong>
            <span>{{ formatTime(session.updatedAt) }}</span>
          </button>
        </el-scrollbar>
      </aside>

      <section class="chat-panel panel">
        <div class="chat-head">
          <div>
            <h3>AI能效顾问</h3>
            <p>回答将结合客户、建筑、企业、设备、测点、能耗、异常、报告和项目建议。</p>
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
              <template v-if="message.result">
                <el-table v-if="message.result.rows.length" :data="paginatedRows(message)" border stripe size="small" class="result-table">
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
                <el-empty v-else description="查询结果为空" :image-size="72" />
                <el-collapse class="sql-collapse">
                  <el-collapse-item title="查看 SQL 与执行信息" name="sql">
                    <pre>{{ message.result.sql }}</pre>
                    <div class="execute-meta">
                      <span>行数：{{ message.result.rowCount }}</span>
                      <span>耗时：{{ message.result.elapsedMs }} ms</span>
                      <span>最多返回 50 行</span>
                    </div>
                  </el-collapse-item>
                </el-collapse>
              </template>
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
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Promotion, Refresh } from '@element-plus/icons-vue'
import MarkdownIt from 'markdown-it'
import DOMPurify from 'dompurify'
import { api } from '@/services/api'

type AiResult = {
  answer: string
  sql: string
  columns: string[]
  rows: Record<string, any>[]
  rowCount: number
  limited: boolean
  elapsedMs: number
}

type Message = {
  id: string
  role: 'user' | 'assistant'
  content: string
  loading?: boolean
  tablePage?: number
  result?: AiResult
}

type Session = {
  id: string
  title: string
  updatedAt: number
  messages: Message[]
}

const STORAGE_KEY = 'zk_ai_consult_sessions'
const TABLE_PAGE_SIZE = 10
const question = ref('')
const loading = ref(false)
const sessions = ref<Session[]>([])
const activeSessionId = ref('')
const messages = ref<Message[]>([])
const scrollbarRef = ref()
const markdown = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true
})

const suggestions = [
  '当前系统里最需要优先处理的能耗问题是什么？',
  '请分析近期异常告警的主要原因和整改优先级。',
  '哪些项目建议最适合转化为节能改造机会？',
  '当前数据质量会不会影响体检报告可信度？'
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
  syncSession()
}

const persist = () => {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(sessions.value.slice(0, 20)))
}

const loadSessions = () => {
  try {
    sessions.value = JSON.parse(localStorage.getItem(STORAGE_KEY) || '[]')
  } catch {
    sessions.value = []
  }
  if (sessions.value.length) {
    activeSessionId.value = sessions.value[0].id
    messages.value = [...sessions.value[0].messages]
  }
}

const syncSession = () => {
  const session = currentSession()
  if (!session) return
  session.messages = [...messages.value]
  session.updatedAt = Date.now()
  if (messages.value[0]?.content) session.title = messages.value[0].content.slice(0, 24)
  sessions.value = [session, ...sessions.value.filter((item) => item.id !== session.id)]
  activeSessionId.value = session.id
  persist()
}

const newSession = () => {
  const session: Session = { id: nowId(), title: '新会话', updatedAt: Date.now(), messages: [] }
  sessions.value = [session, ...sessions.value]
  activeSessionId.value = session.id
  messages.value = []
  persist()
}

const ensureSession = () => {
  if (!currentSession()) newSession()
}

const scrollBottom = async () => {
  await nextTick()
  const wrap = scrollbarRef.value?.wrapRef
  if (wrap) wrap.scrollTop = wrap.scrollHeight
}

const send = async () => {
  const text = question.value.trim()
  if (!text || loading.value) return
  ensureSession()
  question.value = ''
  const assistantId = nowId()
  messages.value.push({ id: nowId(), role: 'user', content: text })
  messages.value.push({ id: assistantId, role: 'assistant', content: '正在理解问题、生成 SQL 并查询数据...', loading: true })
  syncSession()
  await scrollBottom()
  loading.value = true
  try {
    const result = (await api.consultAi({ question: text, domain: 'all' })) as AiResult
    const answerMessage: Message = {
      id: assistantId,
      role: 'assistant',
      content: result.answer || '已完成查询，请查看结果。',
      loading: false,
      tablePage: 1,
      result: { ...result, columns: result.columns || [], rows: result.rows || [] }
    }
    const index = messages.value.findIndex((item) => item.id === assistantId)
    if (index >= 0) messages.value[index] = answerMessage
    else messages.value.push(answerMessage)
    syncSession()
    await scrollBottom()
  } catch (error: any) {
    const message = error?.message || 'AI咨询暂时不可用，请稍后重试。'
    const errorMessage: Message = {
      id: assistantId,
      role: 'assistant',
      content: `${message}\n建议问法：查询2026年6月用电量最高的10个建筑。`,
      loading: false,
      tablePage: 1
    }
    const index = messages.value.findIndex((item) => item.id === assistantId)
    if (index >= 0) messages.value[index] = errorMessage
    else messages.value.push(errorMessage)
    syncSession()
    ElMessage.error(message)
  } finally {
    loading.value = false
  }
}

const askSuggestion = (text: string) => {
  question.value = text
  send()
}

const resetCurrent = () => {
  messages.value = []
  syncSession()
}

const formatTime = (value: number) => {
  if (!value) return ''
  return new Date(value).toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

watch(activeSessionId, () => {
  const session = currentSession()
  messages.value = session ? [...session.messages] : []
  scrollBottom()
})

onMounted(() => {
  loadSessions()
})
</script>

<style scoped>
.ai-consult-page {
  min-height: calc(100vh - 96px);
}

.consult-shell {
  display: grid;
  grid-template-columns: 320px minmax(0, 1fr);
  gap: 16px;
  min-height: calc(100vh - 180px);
}

.panel {
  background: #fff;
  border: 1px solid #e5ecf5;
  border-radius: 8px;
}

.history-panel {
  display: flex;
  flex-direction: column;
  min-height: 620px;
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
  padding: 12px;
}

.history-item {
  width: 100%;
  display: block;
  text-align: left;
  border: 1px solid transparent;
  background: transparent;
  border-radius: 8px;
  padding: 12px;
  cursor: pointer;
  color: #1f2f49;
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

.chat-panel {
  display: flex;
  flex-direction: column;
  min-height: 620px;
}

.message-area {
  flex: 1;
  min-height: 420px;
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
  height: 54px;
  border: 1px solid #dfe7f1;
  border-radius: 6px;
  background: #fff;
  color: #4a5c74;
  font-weight: 700;
  cursor: pointer;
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

.result-table {
  margin-top: 14px;
  white-space: normal;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.sql-collapse {
  margin-top: 12px;
  white-space: normal;
}

pre {
  margin: 0;
  padding: 12px;
  overflow: auto;
  border-radius: 6px;
  background: #0f172a;
  color: #dbeafe;
}

.execute-meta {
  display: flex;
  gap: 16px;
  margin-top: 10px;
  color: #71819a;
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

@media (max-width: 1100px) {
  .consult-shell {
    grid-template-columns: 1fr;
  }

  .history-panel {
    min-height: 220px;
  }
}
</style>
