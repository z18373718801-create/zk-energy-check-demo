import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/stores/user'

export const menuRoutes: RouteRecordRaw[] = [
  { path: '/dashboard', name: 'Dashboard', component: () => import('@/views/Dashboard.vue'), meta: { title: '首页', icon: 'DataBoard' } },
  { path: '/ai-consult', name: 'AiConsult', component: () => import('@/views/ai/AiConsult.vue'), meta: { title: 'AI咨询', icon: 'ChatDotRound' } },
  {
    path: '/basic',
    name: 'BasicArchives',
    redirect: '/basic/customers',
    meta: { title: '基础档案', icon: 'OfficeBuilding' },
    children: [
      { path: 'customers', name: 'Customers', component: () => import('@/views/object/Customers.vue'), meta: { title: '客户管理' } },
      { path: 'buildings', name: 'Buildings', component: () => import('@/views/object/Buildings.vue'), meta: { title: '建筑管理' } },
      { path: 'enterprises', name: 'Enterprises', component: () => import('@/views/object/Enterprises.vue'), meta: { title: '企业管理' } },
      { path: 'devices-points', name: 'DevicesAndPoints', component: () => import('@/views/data/DevicesAndPoints.vue'), meta: { title: '设备与测点' } },
      { path: 'data-import', name: 'DataImport', component: () => import('@/views/data/DataImport.vue'), meta: { title: '数据导入' } }
    ]
  },
  {
    path: '/data-analysis',
    name: 'DataAnalysis',
    redirect: '/data-analysis/electricity',
    meta: { title: '数据分析', icon: 'TrendCharts' },
    children: [
      { path: 'electricity', name: 'ElectricityAnalysis', component: () => import('@/views/analysis/Electricity.vue'), meta: { title: '用电分析' } },
      { path: 'water', name: 'WaterAnalysis', component: () => import('@/views/analysis/Water.vue'), meta: { title: '用水分析' } },
      { path: 'energy', name: 'EnergyAnalysis', component: () => import('@/views/analysis/Energy.vue'), meta: { title: '综合能耗分析' } },
      { path: 'alerts', name: 'Alerts', component: () => import('@/views/check/Alerts.vue'), meta: { title: '异常问题清单' } }
    ]
  },
  { path: '/profile-analysis/energy-profile', name: 'EnergyProfile', component: () => import('@/views/profile/EnergyProfile.vue'), meta: { title: '画像分析', icon: 'Histogram' } },
  {
    path: '/report-analysis',
    name: 'ReportAnalysis',
    redirect: '/report-analysis/tasks',
    meta: { title: '报告分析', icon: 'Document' },
    children: [
      { path: 'tasks', name: 'CheckTasks', component: () => import('@/views/check/Tasks.vue'), meta: { title: '体检任务' } },
      { path: 'results', name: 'CheckResults', component: () => import('@/views/check/Results.vue'), meta: { title: '体检结果' } },
      { path: 'reports', name: 'CheckReports', component: () => import('@/views/report/CheckReports.vue'), meta: { title: '体检报告' } },
      { path: 'suggestions', name: 'SuggestionList', component: () => import('@/views/suggestion/SuggestionList.vue'), meta: { title: '项目建议清单' } }
    ]
  },
  {
    path: '/settings',
    name: 'Settings',
    redirect: '/settings/accounts',
    meta: { title: '系统设置', icon: 'Setting' },
    children: [
      { path: 'accounts', name: 'AccountPermissions', component: () => import('@/views/settings/AccountPermissions.vue'), meta: { title: '账号权限' } },
      { path: 'dictionary', name: 'Dictionary', component: () => import('@/views/settings/Dictionary.vue'), meta: { title: '数据字典' } },
      { path: 'rules', name: 'Rules', component: () => import('@/views/settings/Rules.vue'), meta: { title: '诊断规则设置' } },
      { path: 'carbon', name: 'CarbonFactors', component: () => import('@/views/settings/CarbonFactors.vue'), meta: { title: '碳排因子设置' } },
      {
        path: 'ai-management',
        name: 'AiManagement',
        redirect: '/settings/ai-management/logs',
        meta: { title: 'AI 管理', icon: 'ChatDotRound', hideChildren: true },
        children: [
          { path: 'logs', name: 'AiAuditLogs', component: () => import('@/views/ai/AiManagement.vue'), meta: { title: '问答日志' } },
          { path: 'review', name: 'AiContentReview', component: () => import('@/views/ai/AiManagement.vue'), meta: { title: '内容审核' } },
          { path: 'sensitive-rules', name: 'AiSensitiveRules', component: () => import('@/views/ai/AiManagement.vue'), meta: { title: '敏感信息管理' } },
          { path: 'feedback', name: 'AiFeedback', component: () => import('@/views/ai/AiManagement.vue'), meta: { title: '用户反馈' } }
        ]
      }
    ]
  }
]

const legacyRoutes: RouteRecordRaw[] = [
  { path: '/basic/customers/:id', name: 'CustomerDetail', component: () => import('@/views/object/CustomerDetail.vue'), meta: { title: '客户详情' } },
  { path: '/objects/customers', redirect: '/basic/customers' },
  { path: '/objects/buildings', redirect: '/basic/buildings' },
  { path: '/objects/enterprises', redirect: '/basic/enterprises' },
  { path: '/data/devices', redirect: '/basic/devices-points' },
  { path: '/data/measure-points', redirect: '/basic/devices-points' },
  { path: '/data/points', redirect: '/basic/devices-points' },
  { path: '/data/import', redirect: '/basic/data-import' },
  { path: '/data/quality', redirect: '/basic/data-import' },
  { path: '/data-analysis/import', redirect: '/basic/data-import' },
  { path: '/data-analysis/quality', redirect: '/basic/data-import' },
  { path: '/analysis/electricity', redirect: '/data-analysis/electricity' },
  { path: '/analysis/water', redirect: '/data-analysis/water' },
  { path: '/analysis/energy', redirect: '/data-analysis/energy' },
  { path: '/check/tasks', redirect: '/report-analysis/tasks' },
  { path: '/check/results', redirect: '/report-analysis/results' },
  { path: '/check/alerts', redirect: '/data-analysis/alerts' },
  { path: '/profile-analysis', redirect: '/profile-analysis/energy-profile' },
  { path: '/profile-analysis/alerts', redirect: '/data-analysis/alerts' },
  { path: '/profile-analysis/buildings', redirect: '/profile-analysis/energy-profile' },
  { path: '/profile-analysis/building', redirect: '/profile-analysis/energy-profile' },
  { path: '/profile-analysis/enterprises', redirect: '/profile-analysis/energy-profile' },
  { path: '/profile-analysis/enterprise', redirect: '/profile-analysis/energy-profile' },
  { path: '/profiles/buildings', redirect: '/profile-analysis/energy-profile' },
  { path: '/profiles/building', redirect: '/profile-analysis/energy-profile' },
  { path: '/profiles/enterprises', redirect: '/profile-analysis/energy-profile' },
  { path: '/profiles/enterprise', redirect: '/profile-analysis/energy-profile' },
  { path: '/reports/building', redirect: '/report-analysis/reports' },
  { path: '/reports/enterprise', redirect: '/report-analysis/reports' },
  { path: '/reports/monthly', redirect: '/report-analysis/reports' },
  { path: '/suggestions/list', redirect: '/report-analysis/suggestions' },
  { path: '/suggestions/conversion', redirect: '/report-analysis/suggestions' },
  { path: '/settings/users', redirect: '/settings/accounts' },
  { path: '/settings/roles', redirect: '/settings/accounts' },
  { path: '/ai-management', redirect: '/settings/ai-management/logs' },
  { path: '/ai-management/logs', redirect: '/settings/ai-management/logs' },
  { path: '/ai-management/review', redirect: '/settings/ai-management/review' },
  { path: '/ai-management/sensitive-rules', redirect: '/settings/ai-management/sensitive-rules' },
  { path: '/ai-management/feedback', redirect: '/settings/ai-management/feedback' }
]

const routes: RouteRecordRaw[] = [
  { path: '/login', name: 'Login', component: () => import('@/views/Login.vue'), meta: { title: '登录' } },
  {
    path: '/',
    component: () => import('@/layouts/AppLayout.vue'),
    redirect: '/dashboard',
    children: [...menuRoutes, ...legacyRoutes]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const user = useUserStore()
  if (to.path !== '/login' && !user.isLoggedIn) return '/login'
  if (to.path === '/login' && user.isLoggedIn) return '/dashboard'
  if (to.path !== '/login' && user.isLoggedIn && !user.canAccess(to.path)) return user.firstVisiblePath
})

export default router
