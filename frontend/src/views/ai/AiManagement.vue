<template>
  <div class="page ai-management-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">AI 管理</h1>
        <div class="page-subtitle">问答日志、规则自动审核、人工复审与用户反馈</div>
      </div>
      <el-tag type="info">审核方式：规则自动审核</el-tag>
    </div>

    <el-tabs v-model="activeTab" class="management-tabs" @tab-change="loadActive">
      <el-tab-pane name="logs" label="问答日志">
        <div class="toolbar log-toolbar"><el-button @click="loadActive">刷新日志</el-button></div>
        <AuditTable :rows="rows" :loading="loading" @detail="openDetail" />
      </el-tab-pane>
      <el-tab-pane name="review" label="内容审核">
        <div class="review-note">当前版本不调用外部 AI 审核模型，以下记录由规则自动审核并进入人工复审队列。</div>
        <div class="toolbar log-toolbar"><el-button @click="loadActive">刷新审核记录</el-button></div>
        <AuditTable :rows="rows" :loading="loading" @detail="openDetail" />
      </el-tab-pane>
      <el-tab-pane name="rules" label="敏感信息管理">
        <div class="toolbar">
          <el-input v-model="ruleKeyword" clearable placeholder="搜索规则" style="width: 260px" @keyup.enter="loadRules" />
          <el-button type="primary" @click="openRule()">新增规则</el-button>
        </div>
        <el-table v-loading="loading" :data="rules" border stripe>
          <el-table-column prop="keywordPattern" label="规则" min-width="220" show-overflow-tooltip />
          <el-table-column prop="matchType" label="匹配方式" width="110" />
          <el-table-column prop="category" label="分类" width="130" />
          <el-table-column prop="severity" label="严重程度" width="110" />
          <el-table-column prop="action" label="处理方式" width="110" />
          <el-table-column label="状态" width="90"><template #default="scope"><el-switch v-model="scope.row.enabled" :active-value="1" :inactive-value="0" @change="toggleRule(scope.row)" /></template></el-table-column>
          <el-table-column prop="updatedAt" label="更新时间" width="180" />
          <el-table-column label="操作" width="170" fixed="right"><template #default="scope"><el-button link type="primary" @click="openRule(scope.row)">编辑</el-button><el-button link type="danger" @click="removeRule(scope.row)">删除</el-button></template></el-table-column>
        </el-table>
        <el-pagination v-model:current-page="rulePage" v-model:page-size="pageSize" class="pagination" layout="total, prev, pager, next" :total="ruleTotal" @current-change="loadRules" />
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
import { computed, defineComponent, h, onMounted, reactive, ref, watch } from 'vue'
import { ElButton, ElMessage, ElMessageBox, ElTable, ElTableColumn } from 'element-plus'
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
const feedbackPage = ref(1)
const feedbackTotal = ref(0)
const pageSize = ref(20)
const ruleForm = reactive({ keywordPattern: '', matchType: 'CONTAINS', category: '', severity: 'MEDIUM', action: 'BLOCK', description: '', enabled: true })

const AuditTable = defineComponent({
  props: { rows: { type: Array, required: true }, loading: Boolean },
  emits: ['detail'],
  setup(props, { emit }) {
    return () => h('div', { class: 'audit-table' }, [h(ElTable, { data: props.rows as any[], loading: props.loading, border: true, stripe: true }, { default: () => [
      h(ElTableColumn, { prop: 'username', label: '用户', width: '140' }),
      h(ElTableColumn, { prop: 'contentType', label: '输入/输出', width: '130' }),
      h(ElTableColumn, { prop: 'contentSummary', label: '内容摘要', minWidth: '260', showOverflowTooltip: true }),
      h(ElTableColumn, { prop: 'machineReviewStatus', label: '机器审核', width: '150' }),
      h(ElTableColumn, { prop: 'finalReviewStatus', label: '最终状态', width: '130' }),
      h(ElTableColumn, { prop: 'createdAt', label: '时间', width: '180' }),
      h(ElTableColumn, { label: '操作', width: '120', fixed: 'right' }, { default: (scope: any) => h(ElButton, { link: true, type: 'primary', onClick: () => emit('detail', scope.row) }, () => '查看/审核') })
    ] })])
  }
})

const loadActive = async () => {
  if (activeTab.value === 'rules') return loadRules()
  if (activeTab.value === 'feedback') return loadFeedback()
  loading.value = true
  try {
    const result = await api.getAiAdminLogs({ page: 1, pageSize: 20, status: activeTab.value === 'review' ? 'NEEDS_HUMAN_REVIEW' : '' })
    rows.value = result.records || []
  } catch (error: any) { ElMessage.error(error?.message || '加载审核记录失败') } finally { loading.value = false }
}
const loadRules = async () => { loading.value = true; try { const result = await api.getSensitiveRules({ page: rulePage.value, pageSize: pageSize.value, keyword: ruleKeyword.value }); rules.value = result.records || []; ruleTotal.value = result.total || 0 } catch (error: any) { ElMessage.error(error?.message || '加载敏感规则失败') } finally { loading.value = false } }
const loadFeedback = async () => { loading.value = true; try { const result = await api.getAiAdminFeedback({ page: feedbackPage.value, pageSize: pageSize.value }); feedbackRows.value = result.records || []; feedbackTotal.value = result.total || 0 } catch (error: any) { ElMessage.error(error?.message || '加载反馈失败') } finally { loading.value = false } }
const openDetail = async (row: any) => { detail.value = await api.getAiAdminAudit(row.id); detailVisible.value = true }
const canReview = (item: any) => item?.humanReviewStatus === 'PENDING' || item?.machineReviewStatus === 'NEEDS_HUMAN_REVIEW'
const reviewAudit = async (result: string) => { if (!detail.value) return; await api.reviewAiAdminAudit(detail.value.id, { reviewResult: result, comment: reviewComment.value }); ElMessage.success('审核结果已保存'); detail.value = await api.getAiAdminAudit(detail.value.id); loadActive() }
const messageContent = (_id: any) => '关联消息内容请通过受权限保护的详情查询'
const openRule = (rule?: any) => { editingRule.value = rule || null; Object.assign(ruleForm, rule ? { ...rule } : { keywordPattern: '', matchType: 'CONTAINS', category: '', severity: 'MEDIUM', action: 'BLOCK', description: '', enabled: true }); ruleVisible.value = true }
const saveRule = async () => { try { if (editingRule.value) await api.updateSensitiveRule(editingRule.value.id, ruleForm); else await api.createSensitiveRule(ruleForm); ruleVisible.value = false; ElMessage.success('规则已保存'); loadRules() } catch (error: any) { ElMessage.error(error?.message || '保存规则失败') } }
const toggleRule = async (rule: any) => { try { await api.setSensitiveRuleEnabled(rule.id, Boolean(rule.enabled)) } catch (error: any) { rule.enabled = rule.enabled ? 0 : 1; ElMessage.error(error?.message || '更新规则状态失败') } }
const removeRule = async (rule: any) => { try { await ElMessageBox.confirm('确认删除该敏感规则？', '删除确认', { type: 'warning' }); await api.deleteSensitiveRule(rule.id); ElMessage.success('规则已删除'); loadRules() } catch { /* cancel */ } }
watch(() => route.path, () => { activeTab.value = route.path.endsWith('/review') ? 'review' : route.path.endsWith('/sensitive-rules') ? 'rules' : route.path.endsWith('/feedback') ? 'feedback' : 'logs'; loadActive() })
onMounted(loadActive)
</script>

<style scoped>
.ai-management-page { min-height: calc(100vh - 96px); }
.management-tabs { background: #fff; padding: 16px; border: 1px solid #e5ecf5; border-radius: 8px; }
.toolbar { display: flex; gap: 12px; margin-bottom: 16px; }
.review-note { padding: 12px; margin-bottom: 16px; color: #52657f; background: #f4f8fd; border-radius: 6px; }
.pagination { margin-top: 16px; justify-content: flex-end; }
.history-title { margin: 24px 0 14px; font-weight: 700; color: #17233d; }
.detail-content { white-space: pre-wrap; word-break: break-word; max-height: 260px; overflow: auto; }
.review-actions { display: grid; gap: 12px; margin-top: 24px; }
</style>
