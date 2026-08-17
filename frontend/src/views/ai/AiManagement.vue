<template>
  <div class="page ai-management-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">AI 管理</h1>
        <div class="page-subtitle">生成日志、规则自动审核、人工复审与用户反馈</div>
      </div>
      <el-tag type="info">审核方式：规则自动审核</el-tag>
    </div>

    <el-tabs v-model="activeTab" class="management-tabs" @tab-change="loadActive">
      <el-tab-pane name="logs" label="生成日志">
        <div class="audit-filter">
          <el-date-picker v-model="filters.startDate" type="date" value-format="YYYY-MM-DD" placeholder="开始时间" clearable />
          <el-date-picker v-model="filters.endDate" type="date" value-format="YYYY-MM-DD" placeholder="结束时间" clearable />
          <el-select v-model="filters.contentType" clearable placeholder="类型：全部" class="type-filter">
            <el-option label="全部" value="" />
            <el-option label="用户输入" value="USER_INPUT" />
            <el-option label="AI 生成" value="AI_OUTPUT" />
            <el-option label="完整问答" value="AI_CONSULT" />
          </el-select>
          <el-input v-model="filters.keyword" clearable placeholder="搜索用户、用户输入或 AI 生成内容" class="keyword-filter" @keyup.enter="searchAudits" />
          <el-button type="primary" @click="searchAudits">筛选</el-button>
          <el-button @click="resetAuditFilters">重置</el-button>
        </div>
        <el-table v-loading="loading" :data="rows" class="audit-list" stripe>
          <el-table-column prop="username" label="用户" width="140" />
          <el-table-column label="类型" width="110"><template #default="scope"><el-tag effect="light" :type="contentTypeTag(scope.row.contentType)">{{ contentTypeText(scope.row.contentType) }}</el-tag></template></el-table-column>
          <el-table-column prop="userInput" label="用户输入" min-width="240" show-overflow-tooltip><template #default="scope">{{ auditUserInput(scope.row) }}</template></el-table-column>
          <el-table-column prop="aiOutput" label="AI 生成内容" min-width="300" show-overflow-tooltip><template #default="scope">{{ auditAiOutput(scope.row) }}</template></el-table-column>
          <el-table-column label="状态" width="110"><template #default="scope"><StatusTag :status="scope.row.finalReviewStatus" /></template></el-table-column>
          <el-table-column prop="createdAt" label="时间" width="180" />
          <el-table-column label="操作" width="90" fixed="right"><template #default="scope"><el-button link type="success" @click="openDetail(scope.row)">查看</el-button></template></el-table-column>
        </el-table>
        <el-pagination v-model:current-page="auditPage" v-model:page-size="pageSize" class="pagination" layout="total, prev, pager, next, sizes" :page-sizes="[10, 20, 50]" :total="auditTotal" @current-change="loadActive" @size-change="searchAudits" />
      </el-tab-pane>
      <el-tab-pane name="review" label="内容审核">
        <div class="review-note">当前版本由规则完成智能审核；待人工审核的记录可在详情中执行通过或不通过操作。</div>
        <div class="audit-filter">
          <el-date-picker v-model="filters.startDate" type="date" value-format="YYYY-MM-DD" placeholder="开始时间" clearable />
          <el-date-picker v-model="filters.endDate" type="date" value-format="YYYY-MM-DD" placeholder="结束时间" clearable />
          <el-select v-model="filters.contentType" clearable placeholder="类型：全部" class="type-filter">
            <el-option label="全部" value="" />
            <el-option label="用户输入" value="USER_INPUT" />
            <el-option label="AI 生成" value="AI_OUTPUT" />
            <el-option label="完整问答" value="AI_CONSULT" />
          </el-select>
          <el-input v-model="filters.keyword" clearable placeholder="搜索用户或审核内容" class="keyword-filter" @keyup.enter="searchAudits" />
          <el-button type="primary" @click="searchAudits">筛选</el-button>
          <el-button @click="resetAuditFilters">重置</el-button>
        </div>
        <el-table v-loading="loading" :data="rows" class="audit-list" stripe>
          <el-table-column prop="username" label="用户" width="140" />
          <el-table-column label="类型" width="110"><template #default="scope"><el-tag effect="light" :type="contentTypeTag(scope.row.contentType)">{{ contentTypeText(scope.row.contentType) }}</el-tag></template></el-table-column>
          <el-table-column prop="userInput" label="用户输入" min-width="210" show-overflow-tooltip><template #default="scope">{{ auditUserInput(scope.row) }}</template></el-table-column>
          <el-table-column prop="aiOutput" label="AI 生成内容" min-width="230" show-overflow-tooltip><template #default="scope">{{ auditAiOutput(scope.row) }}</template></el-table-column>
          <el-table-column label="智能审核" width="130"><template #default="scope"><StatusTag :status="scope.row.machineReviewStatus" /></template></el-table-column>
          <el-table-column label="人工审核" width="120"><template #default="scope"><StatusTag :status="scope.row.humanReviewStatus" /></template></el-table-column>
          <el-table-column label="审核结果" width="120"><template #default="scope"><StatusTag :status="scope.row.finalReviewStatus" /></template></el-table-column>
          <el-table-column prop="createdAt" label="时间" width="180" />
          <el-table-column label="操作" width="110" fixed="right"><template #default="scope"><el-button link type="success" @click="openDetail(scope.row)">{{ canReview(scope.row) ? '审核' : '查看' }}</el-button></template></el-table-column>
        </el-table>
        <el-pagination v-model:current-page="auditPage" v-model:page-size="pageSize" class="pagination" layout="total, prev, pager, next, sizes" :page-sizes="[10, 20, 50]" :total="auditTotal" @current-change="loadActive" @size-change="searchAudits" />
      </el-tab-pane>
      <el-tab-pane name="rules" label="敏感词过滤">
        <el-alert v-if="lexiconStatus.enabled" class="lexicon-status" type="success" :closable="false" show-icon>
          <template #title>内置中文敏感词库已启用，共 {{ lexiconStatus.termCount }} 条有效词条</template>
          <div>来源：{{ lexiconStatus.source }}；数据库自定义规则继续同时生效。</div>
        </el-alert>
        <div class="toolbar rule-toolbar">
          <el-input v-model="ruleKeyword" clearable placeholder="搜索敏感词或正则规则" style="width: 300px" @keyup.enter="searchRules" />
          <el-button type="primary" @click="searchRules">搜索</el-button>
          <el-button @click="resetRuleSearch">重置</el-button>
          <el-button type="primary" class="add-rule-button" @click="openRule()">新增规则</el-button>
        </div>
        <el-table v-loading="loading" :data="rules" class="rule-list">
          <el-table-column label="所属词库" min-width="310">
            <template #default="scope">
              <div class="rule-library-cell">
                <el-tag :type="ruleLibraryTag(scope.row.category)" effect="light" round>{{ ruleLibraryName(scope.row.category) }}</el-tag>
                <div class="rule-library-description">{{ ruleLibraryDescription(scope.row) }}</div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="等级" width="110">
            <template #default="scope"><el-tag :type="severityTag(scope.row.severity)" effect="light" round>{{ severityText(scope.row.severity) }}</el-tag></template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="scope"><el-tag :type="isRuleEnabled(scope.row) ? 'success' : 'danger'" effect="light" round>{{ isRuleEnabled(scope.row) ? '启用' : '禁用' }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="createdAt" label="创建时间" width="190" />
          <el-table-column prop="updatedAt" label="更新时间" width="190" />
          <el-table-column label="操作" width="210" fixed="right">
            <template #default="scope">
              <el-button link type="primary" @click="openRule(scope.row)">编辑</el-button>
              <el-button link type="primary" @click="removeRule(scope.row)">删除</el-button>
              <el-button link :type="isRuleEnabled(scope.row) ? 'danger' : 'primary'" @click="setRuleEnabled(scope.row, !isRuleEnabled(scope.row))">{{ isRuleEnabled(scope.row) ? '禁用' : '启用' }}</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination v-model:current-page="rulePage" v-model:page-size="pageSize" class="pagination" layout="total, prev, pager, next, sizes" :page-sizes="[10, 20, 50]" :total="ruleTotal" @current-change="loadRules" @size-change="searchRules" />
      </el-tab-pane>
      <el-tab-pane name="feedback" label="用户反馈">
        <el-table v-loading="loading" :data="feedbackRows" border stripe>
          <el-table-column prop="username" label="用户" width="140" />
          <el-table-column prop="messageId" label="消息" width="100" />
          <el-table-column label="反馈" width="130"><template #default="scope"><el-tag :type="scope.row.feedbackType === 'HELPFUL' ? 'success' : 'danger'">{{ scope.row.feedbackType === 'HELPFUL' ? '有帮助' : '没帮助' }}</el-tag></template></el-table-column>
          <el-table-column prop="feedbackContent" label="意见" min-width="280" show-overflow-tooltip />
          <el-table-column prop="createdAt" label="时间" width="180" />
        </el-table>
        <el-pagination v-model:current-page="feedbackPage" class="pagination" layout="total, prev, pager, next" :total="feedbackTotal" @current-change="loadFeedback" />
      </el-tab-pane>
    </el-tabs>

    <el-drawer v-model="detailVisible" title="审核详情" size="620px">
      <template v-if="detail">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="用户">{{ detail.username }}</el-descriptions-item>
          <el-descriptions-item label="内容类型">{{ detail.contentType }}</el-descriptions-item>
          <el-descriptions-item label="机器审核">{{ detail.machineReviewStatus }}</el-descriptions-item>
          <el-descriptions-item label="命中类别">{{ detail.matchedCategories || '无' }}</el-descriptions-item>
          <el-descriptions-item label="用户输入"><div class="detail-content">{{ detail.inputContent || messageContent(detail.userMessageId) }}</div></el-descriptions-item>
          <el-descriptions-item label="AI 输出"><div class="detail-content">{{ detail.outputContent || messageContent(detail.assistantMessageId) }}</div></el-descriptions-item>
        </el-descriptions>
        <div class="history-title">审核历史</div>
        <el-timeline><el-timeline-item v-for="item in detail.history || []" :key="item.id" :timestamp="item.createdAt">{{ item.reviewType }}：{{ item.beforeStatus || '-' }} → {{ item.afterStatus }}{{ item.comment ? `（${item.comment}）` : '' }}</el-timeline-item></el-timeline>
        <div v-if="canReview(detail)" class="review-actions"><el-button type="success" @click="reviewAudit('PASSED')">通过</el-button><el-button type="danger" @click="reviewAudit('REJECTED')">不通过</el-button><el-input v-model="reviewComment" type="textarea" :rows="3" placeholder="审核备注" /></div>
      </template>
    </el-drawer>

    <el-dialog v-model="ruleVisible" :title="editingRule ? '编辑敏感规则' : '新增敏感规则'" width="560px">
      <el-form label-width="100px"><el-form-item label="规则内容"><el-input v-model="ruleForm.keywordPattern" maxlength="500" /></el-form-item><el-form-item label="匹配方式"><el-select v-model="ruleForm.matchType"><el-option label="EXACT" value="EXACT" /><el-option label="CONTAINS" value="CONTAINS" /><el-option label="REGEX" value="REGEX" /></el-select></el-form-item><el-form-item label="分类"><el-input v-model="ruleForm.category" /></el-form-item><el-form-item label="严重程度"><el-select v-model="ruleForm.severity"><el-option label="LOW" value="LOW" /><el-option label="MEDIUM" value="MEDIUM" /><el-option label="HIGH" value="HIGH" /><el-option label="CRITICAL" value="CRITICAL" /></el-select></el-form-item><el-form-item label="处理方式"><el-select v-model="ruleForm.action"><el-option label="BLOCK" value="BLOCK" /><el-option label="REVIEW" value="REVIEW" /><el-option label="MASK（预留）" value="MASK" /></el-select></el-form-item><el-form-item label="说明"><el-input v-model="ruleForm.description" type="textarea" /></el-form-item></el-form>
      <template #footer><el-button @click="ruleVisible = false">取消</el-button><el-button type="primary" @click="saveRule">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { defineComponent, h, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, ElTag } from 'element-plus'
import { useRoute } from 'vue-router'
import { api } from '@/services/api'

const route = useRoute()
const activeTab = ref(route.path.endsWith('/review') ? 'review' : route.path.endsWith('/sensitive-rules') ? 'rules' : route.path.endsWith('/feedback') ? 'feedback' : 'logs')
const rows = ref<any[]>([])
const rules = ref<any[]>([])
const feedbackRows = ref<any[]>([])
const loading = ref(false)
const detailVisible = ref(false)
const detail = ref<any>(null)
const reviewComment = ref('')
const ruleVisible = ref(false)
const editingRule = ref<any>(null)
const ruleKeyword = ref('')
const rulePage = ref(1)
const ruleTotal = ref(0)
const lexiconStatus = reactive({ enabled: false, termCount: 0, source: '' })
const feedbackPage = ref(1)
const feedbackTotal = ref(0)
const pageSize = ref(20)
const auditPage = ref(1)
const auditTotal = ref(0)
const filters = reactive({ startDate: '', endDate: '', contentType: '', keyword: '' })
const ruleForm = reactive({ keywordPattern: '', matchType: 'CONTAINS', category: '', severity: 'MEDIUM', action: 'BLOCK', description: '', enabled: true })

const statusText: Record<string, string> = {
  PASSED: '通过', REJECTED: '拒绝', PENDING: '待审核', NEEDS_HUMAN_REVIEW: '待人工审核', NOT_REQUIRED: '无需审核'
}
const statusTagType = (status: string): 'success' | 'danger' | 'warning' => status === 'PASSED' || status === 'NOT_REQUIRED' ? 'success' : status === 'REJECTED' ? 'danger' : 'warning'
const StatusTag = defineComponent({
  props: { status: { type: String, default: '' } },
  setup(props) {
    return () => h(ElTag, { type: statusTagType(props.status), effect: 'light', round: true }, () => statusText[props.status] || props.status || '-')
  }
})
const contentTypeLabels: Record<string, string> = { USER_INPUT: '用户输入', AI_OUTPUT: 'AI 生成', AI_CONSULT: '完整问答' }
const contentTypeText = (type: string) => contentTypeLabels[type] || type || '-'
const contentTypeTag = (type: string): 'success' | 'primary' | 'info' => type === 'AI_OUTPUT' ? 'success' : type === 'USER_INPUT' ? 'primary' : 'info'
const auditUserInput = (row: any) => row.userInput || '-'
const auditAiOutput = (row: any) => row.aiOutput || '-'
const ruleLibraryNames: Record<string, string> = {
  PHONE: '个人信息词库', EMAIL: '个人信息词库', BANK_CARD: '金融信息词库', ID_DOCUMENT: '身份信息词库', CREDENTIAL: '凭证安全词库', CUSTOM: '自定义词库'
}
const ruleLibraryDescriptions: Record<string, string> = {
  PHONE: '包含手机号码等个人联系方式', EMAIL: '包含电子邮箱等个人联系方式', BANK_CARD: '包含银行卡号等金融敏感信息', ID_DOCUMENT: '包含身份证件等身份敏感信息', CREDENTIAL: '包含密码、密钥等认证凭证', CUSTOM: '包含管理员配置的自定义敏感内容'
}
const ruleLibraryName = (category: string) => ruleLibraryNames[category] || category || '未分类词库'
const ruleLibraryDescription = (rule: any) => rule.description || ruleLibraryDescriptions[rule.category] || '自定义敏感信息检测规则'
const ruleLibraryTag = (category: string): 'primary' | 'success' | 'warning' | 'danger' | 'info' => {
  if (category === 'CREDENTIAL') return 'danger'
  if (category === 'BANK_CARD') return 'warning'
  if (category === 'PHONE' || category === 'EMAIL' || category === 'ID_DOCUMENT') return 'primary'
  return 'info'
}
const severityLabels: Record<string, string> = { LOW: '低', MEDIUM: '中', HIGH: '高', CRITICAL: '严重' }
const severityText = (severity: string) => severityLabels[severity] || severity || '-'
const severityTag = (severity: string): 'info' | 'warning' | 'danger' => severity === 'CRITICAL' || severity === 'HIGH' ? 'danger' : severity === 'MEDIUM' ? 'warning' : 'info'
const isRuleEnabled = (rule: any) => rule?.enabled === true || Number(rule?.enabled) === 1

const enrichAuditRows = async (records: any[]) => {
  const enriched = await Promise.all(records.map(async (row) => {
    if (row.userInput || row.aiOutput) return row
    try {
      const item = await api.getAiAdminAudit(row.id)
      return { ...row, userInput: item.inputContent || '', aiOutput: item.outputContent || '' }
    } catch {
      return row
    }
  }))
  const conversations = new Map<string, { userInput: string; aiOutput: string }>()
  enriched.forEach((row) => {
    const key = row.userMessageId ? String(row.userMessageId) : ''
    if (!key) return
    const current = conversations.get(key) || { userInput: '', aiOutput: '' }
    if (row.userInput) current.userInput = row.userInput
    if (row.aiOutput) current.aiOutput = row.aiOutput
    conversations.set(key, current)
  })
  return enriched.map((row) => {
    const conversation = row.userMessageId ? conversations.get(String(row.userMessageId)) : undefined
    return conversation ? { ...row, userInput: row.userInput || conversation.userInput, aiOutput: row.aiOutput || conversation.aiOutput } : row
  })
}

const loadActive = async () => {
  if (activeTab.value === 'rules') return loadRules()
  if (activeTab.value === 'feedback') return loadFeedback()
  loading.value = true
  try {
    const result = await api.getAiAdminLogs({
      page: auditPage.value,
      pageSize: pageSize.value,
      status: '',
      contentType: filters.contentType,
      keyword: filters.keyword,
      startDate: filters.startDate,
      endDate: filters.endDate
    })
    rows.value = await enrichAuditRows(result.records || [])
    auditTotal.value = result.total || 0
  } catch (error: any) { ElMessage.error(error?.message || '加载审核记录失败') } finally { loading.value = false }
}
const searchAudits = () => { auditPage.value = 1; loadActive() }
const resetAuditFilters = () => { Object.assign(filters, { startDate: '', endDate: '', contentType: '', keyword: '' }); searchAudits() }
const loadRules = async () => { loading.value = true; try { const [result, status] = await Promise.all([api.getSensitiveRules({ page: rulePage.value, pageSize: pageSize.value, keyword: ruleKeyword.value }), api.getSensitiveLexiconStatus().catch(() => null)]); rules.value = result.records || []; ruleTotal.value = result.total || 0; if (status) Object.assign(lexiconStatus, status) } catch (error: any) { ElMessage.error(error?.message || '加载敏感规则失败') } finally { loading.value = false } }
const searchRules = () => { rulePage.value = 1; loadRules() }
const resetRuleSearch = () => { ruleKeyword.value = ''; searchRules() }
const loadFeedback = async () => { loading.value = true; try { const result = await api.getAiAdminFeedback({ page: feedbackPage.value, pageSize: pageSize.value }); feedbackRows.value = result.records || []; feedbackTotal.value = result.total || 0 } catch (error: any) { ElMessage.error(error?.message || '加载反馈失败') } finally { loading.value = false } }
const openDetail = async (row: any) => { detail.value = await api.getAiAdminAudit(row.id); detailVisible.value = true }
const canReview = (item: any) => item?.humanReviewStatus === 'PENDING' || item?.machineReviewStatus === 'NEEDS_HUMAN_REVIEW'
const reviewAudit = async (result: string) => { if (!detail.value) return; await api.reviewAiAdminAudit(detail.value.id, { reviewResult: result, comment: reviewComment.value }); ElMessage.success('审核结果已保存'); detail.value = await api.getAiAdminAudit(detail.value.id); loadActive() }
const messageContent = (_id: any) => '关联消息内容请通过受权限保护的详情查询'
const openRule = (rule?: any) => { editingRule.value = rule || null; Object.assign(ruleForm, rule ? { ...rule } : { keywordPattern: '', matchType: 'CONTAINS', category: '', severity: 'MEDIUM', action: 'BLOCK', description: '', enabled: true }); ruleVisible.value = true }
const saveRule = async () => { try { if (editingRule.value) await api.updateSensitiveRule(editingRule.value.id, ruleForm); else await api.createSensitiveRule(ruleForm); ruleVisible.value = false; ElMessage.success('规则已保存'); loadRules() } catch (error: any) { ElMessage.error(error?.message || '保存规则失败') } }
const setRuleEnabled = async (rule: any, enabled: boolean) => { try { await api.setSensitiveRuleEnabled(rule.id, enabled); rule.enabled = enabled ? 1 : 0; ElMessage.success(enabled ? '规则已启用' : '规则已禁用') } catch (error: any) { ElMessage.error(error?.message || '更新规则状态失败') } }
const removeRule = async (rule: any) => { try { await ElMessageBox.confirm('确认删除该敏感规则？', '删除确认', { type: 'warning' }); await api.deleteSensitiveRule(rule.id); ElMessage.success('规则已删除'); loadRules() } catch { /* cancel */ } }
watch(() => route.path, () => { activeTab.value = route.path.endsWith('/review') ? 'review' : route.path.endsWith('/sensitive-rules') ? 'rules' : route.path.endsWith('/feedback') ? 'feedback' : 'logs'; auditPage.value = 1; loadActive() })
onMounted(loadActive)
</script>

<style scoped>
.ai-management-page { min-height: calc(100vh - 96px); }
.management-tabs { background: #fff; padding: 16px; border: 1px solid #e5ecf5; border-radius: 8px; }
.toolbar { display: flex; gap: 12px; margin-bottom: 16px; }
.rule-toolbar { align-items: center; padding: 16px; background: #f8fafc; border: 1px solid #e8eef5; border-radius: 8px; }
.lexicon-status { margin-bottom: 16px; }
.add-rule-button { margin-left: auto; }
.rule-list { width: 100%; border-top: 1px solid #e8eef5; }
.rule-list :deep(.el-table__header th) { height: 48px; color: #516176; background: #f8fafc; font-weight: 600; }
.rule-list :deep(.el-table__row td) { padding: 14px 0; }
.rule-library-cell { display: flex; flex-direction: column; align-items: flex-start; gap: 7px; }
.rule-library-description { max-width: 360px; color: #8591a3; font-size: 13px; line-height: 1.4; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.audit-filter { display: flex; align-items: center; gap: 10px; padding: 16px; margin-bottom: 16px; background: #f8fafc; border: 1px solid #e8eef5; border-radius: 8px; }
.audit-filter :deep(.el-date-editor) { width: 158px; }
.type-filter { width: 150px; }
.keyword-filter { flex: 1; min-width: 240px; }
.audit-list { width: 100%; border-top: 1px solid #e8eef5; }
.audit-list :deep(.el-table__header th) { height: 48px; color: #516176; background: #f8fafc; font-weight: 600; }
.audit-list :deep(.el-table__row td) { padding: 14px 0; }
.review-note { padding: 12px; margin-bottom: 16px; color: #52657f; background: #f4f8fd; border-radius: 6px; }
.pagination { margin-top: 16px; justify-content: flex-end; }
.history-title { margin: 24px 0 14px; font-weight: 700; color: #17233d; }
.detail-content { white-space: pre-wrap; word-break: break-word; max-height: 260px; overflow: auto; }
.review-actions { display: grid; gap: 12px; margin-top: 24px; }
@media (max-width: 1100px) { .audit-filter, .rule-toolbar { flex-wrap: wrap; } .keyword-filter { flex-basis: 320px; } .add-rule-button { margin-left: 0; } }
</style>
