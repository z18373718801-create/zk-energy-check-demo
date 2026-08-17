const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api'

const codeMaps: Record<string, Record<string, string>> = {
  customerType: { school: '学校', hospital: '医院', park: '园区', enterprise: '企业', government: '机关', commercial: '商业建筑' },
  serviceStage: { first_visit: '初访', checking: '体检', proposal: '方案', implementation: '实施', hosting: '托管' },
  cooperationMode: { check: '体检', retrofit: '改造', emc: 'EMC', hosting: '托管', service: '技术服务' },
  buildingType: { school_teaching: '学校教学楼', public: '公共建筑', hospital: '医院', office: '办公', commercial: '商业', venue: '场馆' },
  industry: { machinery: '机械制造', electronics: '电子', food: '食品', textile: '纺织', chemical: '化工', other: '其他' },
  energyType: { electricity: '电', water: '水', gas: '气', heat: '热', cold: '冷', steam: '蒸汽', compressed_air: '压缩空气' },
  deviceType: { electric_meter: '智能电表', water_meter: '智能水表', gas_meter: '气表', ac_loop: '空调回路', lighting_loop: '照明回路', air_compressor: '空压机', pump: '水泵', gateway: '网关设备', environment_sensor: '环境传感器' },
  communication: { excel: 'Excel', api: 'API', mqtt: 'MQTT' },
  onlineStatus: { online: '在线', offline: '离线', unknown: '未知' },
  dataType: { numeric: '数值', status: '状态' },
  checkStatus: { not_started: '未开始', running: '运行中', completed: '已完成', reported: '已生成报告' },
  alertType: { electricity: '用电', water: '用水', building: '建筑', enterprise: '企业' },
  alertLevel: { normal: '一般', medium: '中等', serious: '严重' },
  qualityLevel: { normal: '低', medium: '中', serious: '高' },
  issueType: { missing_value: '缺失值', unit_mismatch: '单位不一致', spike: '异常突增', duplicate: '重复值', negative_value: '负值', point_not_found: '测点不匹配', granularity_mixed: '粒度混用', continuity_gap: '时间不连续' },
  issueStatus: { pending: '待处理', processed: '已处理', ignored: '已忽略' },
  projectType: { ac_optimization: '空调运行优化', water_leakage: '水管网漏损治理', central_ac: '中央空调专项诊断', air_compressor: '空压站专项体检' },
  measure: { control_strategy: '控制策略', operation_check: '运维排查', system_optimization: '系统优化' },
  level: { low: '低', medium: '中', high: '高' },
  priority: { low: '低', medium: '中', high: '高' },
  projectStatus: { pending: '待沟通', surveyed: '已踏勘', approved: '已立项', converted: '已转化' },
  reportType: { building_check: '建筑体检报告', enterprise_check: '企业体检报告', monthly_brief: '月度能源简报' },
  reportStatus: { reviewing: '待复核', ready: '可下载', draft: '草稿' },
  enabledStatus: { enabled: '启用', disabled: '停用' },
  acType: { split: '分体空调', vrf: '多联机', central: '中央空调' },
  lightingType: { normal: '普通照明', smart: '智能照明', mixed: '混合' },
  ruleCategory: { electricity: '用电', water: '用水', building: '建筑', enterprise: '企业' },
  objectType: { building: '建筑', enterprise: '企业' }
}

const toCamel = (key: string) => key.replace(/_([a-z])/g, (_, char: string) => char.toUpperCase())
const pick = (row: Record<string, any>, ...keys: string[]) => keys.map((key) => row[key]).find((value) => value !== undefined && value !== null && value !== '')
const label = (map: keyof typeof codeMaps, value: unknown) => {
  const raw = String(value ?? '')
  return codeMaps[map]?.[raw] || raw
}

const camelizeObject = (input: Record<string, any>) => {
  const result: Record<string, any> = { ...input }
  Object.entries(input).forEach(([key, value]) => {
    result[toCamel(key)] = value
  })
  return result
}

const normalizeRow = (path: string, input: Record<string, any>) => {
  const row = camelizeObject(input)
  if (Array.isArray(row.sections)) {
    row.sections = row.sections.map((item: Record<string, any>) => camelizeObject(item))
  }

  if (path.includes('/customers')) {
    row.type = pick(row, 'type') || label('customerType', row.typeCode)
    row.region = pick(row, 'region') || [row.regionProvince, row.regionCity, row.regionDistrict].filter(Boolean).join('')
    row.contact = pick(row, 'contact', 'contactName')
    row.phone = pick(row, 'phone', 'contactPhone')
    row.stage = pick(row, 'stage') || label('serviceStage', row.serviceStageCode)
    row.mode = pick(row, 'mode') || label('cooperationMode', row.cooperationModeCode)
  }

  if (path.includes('/buildings')) {
    row.customerName = pick(row, 'customerName')
    row.type = pick(row, 'type') || label('buildingType', row.typeCode)
    row.users = pick(row, 'users', 'userCount')
    row.acType = pick(row, 'acType') || label('acType', row.acTypeCode)
    row.lightingType = pick(row, 'lightingType') || label('lightingType', row.lightingTypeCode)
    row.metering = pick(row, 'metering', 'hasSubMetering')
    row.waterMeter = pick(row, 'waterMeter', 'hasWaterMeter')
    row.grade = pick(row, 'grade', 'gradeCode')
    row.score = pick(row, 'score')
  }

  if (path.includes('/enterprises')) {
    row.customerName = pick(row, 'customerName')
    row.industry = pick(row, 'industry') || label('industry', row.industryCode)
    row.employees = pick(row, 'employees', 'employeeCount')
    row.energyTypes = Array.isArray(row.energyTypes) ? row.energyTypes : String(row.energyTypes || '').split(/[、,]/).filter(Boolean)
    row.grade = pick(row, 'grade', 'gradeCode')
    row.score = pick(row, 'score')
  }

  if (path.includes('/devices')) {
    const rawObjectType = pick(row, 'objectType')
    const objectId = Number(pick(row, 'objectId', 'buildingId', 'enterpriseId'))
    row.type = pick(row, 'type') || label('deviceType', row.typeCode)
    row.objectType = label('objectType', rawObjectType)
    row.objectId = objectId || pick(row, 'objectId', 'buildingId', 'enterpriseId')
    row.objectName = pick(row, 'objectName')
    row.communication = pick(row, 'communication') || label('communication', row.communicationCode)
    row.status = pick(row, 'status') || label('onlineStatus', row.onlineStatusCode)
  }

  if (path.includes('/measure-points')) {
    row.deviceName = pick(row, 'deviceName')
    row.dataType = pick(row, 'dataType') || label('dataType', row.dataTypeCode)
    row.energyType = pick(row, 'energyType') || label('energyType', row.energyTypeCode)
    row.analysis = pick(row, 'analysis', 'isAnalysisEnabled')
    row.check = pick(row, 'check', 'isCheckEnabled')
  }

  if (path.includes('/rules')) {
    row.category = pick(row, 'category') || label('ruleCategory', row.categoryCode)
    row.logic = pick(row, 'logic', 'logicText')
    row.threshold = pick(row, 'threshold') || `${pick(row, 'thresholdValue') ?? ''}${pick(row, 'thresholdUnit') ?? ''}`
    row.enabled = row.enabled === 1 ? '启用' : row.enabled === 0 ? '停用' : row.enabled
  }

  if (path.includes('/check-tasks')) {
    row.objectName = pick(row, 'objectName')
    row.qualityGrade = pick(row, 'qualityGrade', 'qualityGradeCode')
    row.grade = pick(row, 'grade', 'gradeCode')
    row.status = pick(row, 'status') || label('checkStatus', row.statusCode)
  }

  if (path.includes('/alerts')) {
    row.code = pick(row, 'code', 'alertNo')
    row.type = pick(row, 'type') || label('alertType', row.alertTypeCode)
    row.ruleCode = pick(row, 'ruleCode') || (row.ruleId ? `规则${row.ruleId}` : '')
    row.objectName = pick(row, 'objectName') || (row.buildingId ? `建筑ID:${row.buildingId}` : row.enterpriseId ? `企业ID:${row.enterpriseId}` : '')
    row.time = pick(row, 'time', 'occurredAt')
    row.level = pick(row, 'level') || label('alertLevel', row.severityCode)
    row.status = pick(row, 'status') || (row.statusCode === 'pending' ? '未处理' : row.statusCode === 'confirmed' ? '已确认' : label('issueStatus', row.statusCode))
  }

  if (path.includes('/project-suggestions')) {
    row.sourceAlert = pick(row, 'sourceAlert')
    row.objectName = pick(row, 'objectName') || (row.buildingId ? `建筑ID:${row.buildingId}` : row.enterpriseId ? `企业ID:${row.enterpriseId}` : '')
    row.type = pick(row, 'type') || label('projectType', row.projectTypeCode)
    row.measure = pick(row, 'measure') || label('measure', row.measureCode)
    row.investment = pick(row, 'investment') || label('level', row.investmentLevelCode)
    row.potential = pick(row, 'potential') || label('level', row.savingPotentialCode)
    row.mode = pick(row, 'mode') || label('cooperationMode', row.serviceModeCode)
    row.priority = pick(row, 'priority') || label('priority', row.priorityCode)
    row.status = pick(row, 'status') || label('projectStatus', row.statusCode)
  }

  if (path.includes('/profiles/')) {
    row.metrics = Array.isArray(row.metrics) ? row.metrics.map((item: Record<string, any>) => camelizeObject(item)) : []
    row.conclusions = Array.isArray(row.conclusions) ? row.conclusions.map((item: Record<string, any>) => camelizeObject(item)) : []
    row.objectName = pick(row, 'objectName', 'name')
    row.name = pick(row, 'name', 'objectName')
    row.type = pick(row, 'type', 'objectTypeCode') || label('buildingType', row.typeCode)
    row.industry = pick(row, 'industry', 'objectTypeCode') || label('industry', row.industryCode)
    row.area = Number(pick(row, 'area') || 0)
    row.users = pick(row, 'users', 'userCount')
    row.employees = pick(row, 'employees', 'employeeCount')
    row.acType = pick(row, 'acType') || label('acType', row.acTypeCode)
    row.lightingType = pick(row, 'lightingType') || label('lightingType', row.lightingTypeCode)
    row.metering = pick(row, 'metering', 'hasSubMetering')
    row.waterMeter = pick(row, 'waterMeter', 'hasWaterMeter')
    row.outputValue = Number(pick(row, 'outputValue') || 0)
    row.outputAmount = Number(pick(row, 'outputAmount') || 0)
    row.energyTypes = Array.isArray(row.energyTypes) ? row.energyTypes : String(row.energyTypes || '').split(/[、,]/).filter(Boolean)
    row.grade = pick(row, 'grade', 'gradeCode')
    row.qualityGrade = pick(row, 'qualityGrade', 'qualityGradeCode')
    row.score = Number(pick(row, 'score') || 0)
    row.weekendRatio = Number(pick(row, 'weekendRatio') || 0)
    row.nightRatio = Number(pick(row, 'nightRatio') || 0)
    row.alertCount = Number(pick(row, 'alertCount') || 0)
    row.projectCount = Number(pick(row, 'projectCount') || 0)
  }

  if (path.includes('/carbon-factors')) {
    row.energy = pick(row, 'energy') || label('energyType', row.energyTypeCode)
    row.factor = pick(row, 'factor', 'factorValue')
    row.unit = pick(row, 'unit', 'factorUnit')
    row.region = pick(row, 'region', 'regionCode')
    row.status = pick(row, 'status') || label('enabledStatus', row.statusCode)
  }

  return row
}

const normalizeResponse = <T>(path: string, data: T): T => {
  if (Array.isArray(data)) return data.map((row) => (row && typeof row === 'object' ? normalizeRow(path, row as Record<string, any>) : row)) as T
  if (data && typeof data === 'object') {
    const objectData = data as Record<string, any>
    const result: Record<string, any> = { ...objectData }
    ;['alerts', 'reports', 'buildings', 'enterprises'].forEach((key) => {
      if (Array.isArray(result[key])) result[key] = normalizeResponse(`/${key}`, result[key])
    })
    return result as T
  }
  return data
}

type ApiRequestOptions = RequestInit & { skipGlobalLoading?: boolean }

const emitApiLoading = (delta: 1 | -1) => {
  if (typeof window === 'undefined') return
  window.dispatchEvent(new CustomEvent('zk-api-loading', { detail: { delta } }))
}

const withApiLoading = async <T>(task: () => Promise<T>) => {
  emitApiLoading(1)
  try {
    return await task()
  } finally {
    emitApiLoading(-1)
  }
}

const runApiTask = async <T>(options: ApiRequestOptions, task: () => Promise<T>) => {
  return options.skipGlobalLoading ? task() : withApiLoading(task)
}

const headerRecord = (headers?: HeadersInit) => {
  const result: Record<string, string> = {}
  if (!headers) return result
  if (headers instanceof Headers) {
    headers.forEach((value, key) => {
      result[key] = value
    })
  } else if (Array.isArray(headers)) {
    headers.forEach(([key, value]) => {
      result[key] = value
    })
  } else {
    Object.assign(result, headers)
  }
  return result
}

const authHeaders = (): Record<string, string> => {
  const token = localStorage.getItem('zk_user_token')
  return token ? { Authorization: `Bearer ${token}` } : {}
}

const clearSessionOnUnauthorized = (status: number) => {
  // A 403 means the session is valid but the role lacks this permission.
  // Keep the user signed in so the UI can show an access-denied message.
  if (status !== 401) return
  ;['zk_user_name', 'zk_user_role', 'zk_user_token', 'zk_user_menus', 'zk_user_permissions'].forEach((key) => {
    localStorage.removeItem(key)
  })
  if (window.location.pathname !== '/login') {
    window.location.href = '/login'
  }
}

const request = async <T = any>(path: string, options: ApiRequestOptions = {}) => {
  return runApiTask(options, async () => {
    const { skipGlobalLoading, ...fetchOptions } = options
    const isFormData = options.body instanceof FormData
    const response = await fetch(`${API_BASE_URL}${path}`, {
      ...fetchOptions,
      headers: isFormData
        ? { ...authHeaders(), ...headerRecord(options.headers) }
        : {
            'Content-Type': 'application/json',
            ...authHeaders(),
            ...headerRecord(options.headers)
          }
    })
    if (!response.ok) {
      clearSessionOnUnauthorized(response.status)
      const text = await response.text().catch(() => '')
      let message = text || `HTTP ${response.status}`
      let payload: any = undefined
      try {
        payload = JSON.parse(text)
        message = payload?.message || message
      } catch {
        // Keep the original response text when it is not JSON.
      }
      const error: any = new Error(message)
      error.status = response.status
      error.payload = payload
      error.code = payload?.code
      throw error
    }
    if (response.status === 204) return null as T
    const text = await response.text()
    if (!text) return null as T
    return normalizeResponse(path, JSON.parse(text)) as T
  })
}

const blobRequest = async (path: string, options: ApiRequestOptions = {}) => {
  return runApiTask(options, async () => {
    const { skipGlobalLoading, ...fetchOptions } = options
    const response = await fetch(`${API_BASE_URL}${path}`, {
      ...fetchOptions,
      headers: {
        ...authHeaders(),
        ...headerRecord(options.headers)
      }
    })
    if (!response.ok) {
      clearSessionOnUnauthorized(response.status)
      const text = await response.text().catch(() => '')
      let message = text || `HTTP ${response.status}`
      try {
        const body = JSON.parse(text)
        message = body?.message || message
      } catch {
        // Keep the raw server message.
      }
      throw new Error(message)
    }
    return response.blob()
  })
}

const textRequest = async (path: string, options: ApiRequestOptions = {}) => {
  return runApiTask(options, async () => {
    const { skipGlobalLoading, ...fetchOptions } = options
    const response = await fetch(`${API_BASE_URL}${path}`, {
      ...fetchOptions,
      headers: {
        ...authHeaders(),
        ...headerRecord(options.headers)
      }
    })
    if (!response.ok) {
      clearSessionOnUnauthorized(response.status)
      const text = await response.text().catch(() => '')
      throw new Error(text || `HTTP ${response.status}`)
    }
    return response.text()
  })
}

const saveBlob = async (path: string, filename: string, options: ApiRequestOptions = {}) => {
  const blob = await blobRequest(path, options)
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}

const openBlob = async (path: string, mimeType = 'application/pdf') => {
  const blob = await blobRequest(path)
  const url = URL.createObjectURL(new Blob([blob], { type: mimeType }))
  window.open(url, '_blank', 'noopener,noreferrer')
}

const queryString = (params: Record<string, any> = {}) => {
  const search = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') search.set(key, String(value))
  })
  const text = search.toString()
  return text ? `?${text}` : ''
}

export const api = {
  login: (username: string, password: string) =>
    request('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password })
    }),
  getCurrentUser: () => request('/auth/me'),
  register: (payload: Record<string, any>) =>
    request('/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload)
    }),
  getMenus: () => request('/menus'),
  getDashboard: () => request('/dashboard'),
  getAiSessions: () => request('/ai/sessions'),
  createAiSession: () => request('/ai/sessions', { method: 'POST' }),
  deleteAiSession: (id: string | number) => request(`/ai/sessions/${id}`, { method: 'DELETE' }),
  getAiAgreementStatus: () => request('/ai/agreement/status'),
  acceptAiAgreement: () => request('/ai/agreement/accept', { method: 'POST' }),
  consultAi: (payload: { question: string; domain?: string; sessionId?: string | number }) =>
    request('/ai/consult', { method: 'POST', body: JSON.stringify(payload), skipGlobalLoading: true }),
  submitAiFeedback: (messageId: string | number, payload: { sessionId: string | number; feedbackType: string; feedbackContent?: string }) =>
    request(`/ai/messages/${messageId}/feedback`, { method: 'POST', body: JSON.stringify(payload) }),
  getAiAdminLogs: (params: Record<string, any> = {}) => request(`/admin/ai/logs${queryString(params)}`),
  getAiAdminAudit: (id: string | number) => request(`/admin/ai/audits/${id}`),
  reviewAiAdminAudit: (id: string | number, payload: { reviewResult: string; comment?: string }) =>
    request(`/admin/ai/audits/${id}/review`, { method: 'POST', body: JSON.stringify(payload) }),
  getSensitiveRules: (params: Record<string, any> = {}) => request(`/admin/ai/sensitive-rules${queryString(params)}`),
  getSensitiveLexiconStatus: () => request('/admin/ai/sensitive-lexicon/status'),
  createSensitiveRule: (payload: Record<string, any>) => request('/admin/ai/sensitive-rules', { method: 'POST', body: JSON.stringify(payload) }),
  updateSensitiveRule: (id: string | number, payload: Record<string, any>) => request(`/admin/ai/sensitive-rules/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteSensitiveRule: (id: string | number) => request(`/admin/ai/sensitive-rules/${id}`, { method: 'DELETE' }),
  setSensitiveRuleEnabled: (id: string | number, enabled: boolean) => request(`/admin/ai/sensitive-rules/${id}/enabled`, { method: 'POST', body: JSON.stringify({ enabled }) }),
  getAiAdminFeedback: (params: Record<string, any> = {}) => request(`/admin/ai/feedback${queryString(params)}`),
  getCustomers: () => request('/customers'),
  getCustomerDetail: (id: number) => request(`/customers/${id}/detail`),
  getResourceSummary: (resource: string) => request(`/${resource}/summary`),
  getBuildings: () => request('/buildings'),
  getEnterprises: () => request('/enterprises'),
  getDevices: () => request('/devices'),
  getMeasurePoints: () => request('/measure-points'),
  getMonthlyEnergy: () => request('/analysis/monthly'),
  getHourlyEnergy: () => request('/analysis/hourly'),
  getAnalysisSummary: (params: Record<string, any>) => request(`/analysis/summary${queryString(params)}`),
  getAnalysisTrend: (params: Record<string, any>) => request(`/analysis/trend${queryString(params)}`),
  getAnalysisTop: (params: Record<string, any>) => request(`/analysis/top${queryString(params)}`),
  getNightWeekend: (params: Record<string, any>) => request(`/analysis/night-weekend${queryString(params)}`),
  getAnalysisCurve: (params: Record<string, any>) => request(`/analysis/curve${queryString(params)}`),
  getRules: () => request('/rules'),
  getCheckTasks: () => request('/check-tasks'),
  createCheckTask: (payload: Record<string, any>) => request('/check-tasks', { method: 'POST', body: JSON.stringify(payload) }),
  updateCheckTask: (id: number, payload: Record<string, any>) => request(`/check-tasks/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteCheckTask: (id: number) => request(`/check-tasks/${id}`, { method: 'DELETE' }),
  runCheckTask: (id: number) => request(`/check-tasks/${id}/run`, { method: 'POST' }),
  getCheckTaskResult: (id: number) => request(`/check-tasks/${id}/result`),
  generateTaskReport: (id: number) => request(`/check-tasks/${id}/reports`, { method: 'POST' }),
  batchGenerateTaskReports: (ids: number[]) => request('/check-tasks/reports/batch', { method: 'POST', body: JSON.stringify({ ids }) }),
  getAlerts: () => request('/alerts'),
  runRealtimeAlertDetection: () => request('/alerts/realtime-detect', { method: 'POST' }),
  getReports: () => request('/reports'),
  getReport: (id: number) => request(`/reports/${id}`),
  updateReportConclusion: (id: number, conclusion: string) =>
    request(`/reports/${id}/conclusion`, { method: 'PUT', body: JSON.stringify({ conclusion }) }),
  getReportPreview: (id: number) => textRequest(`/reports/${id}/preview`),
  getReportPdfBlob: (id: number) => blobRequest(`/reports/${id}/pdf`),
  askReport: (id: number, question: string) => request(`/reports/${id}/ask`, { method: 'POST', body: JSON.stringify({ question }) }),
  openReportPdf: (id: number) => openBlob(`/reports/${id}/pdf`),
  downloadReport: (id: number, filename = '体检报告.pdf') => saveBlob(`/reports/${id}/download`, filename),
  getProjectSuggestions: () => request('/project-suggestions'),
  getProjectSuggestion: (id: number) => request(`/project-suggestions/${id}`),
  updateProjectStatus: (id: number, status: string) => request(`/project-suggestions/${id}/status`, { method: 'PUT', body: JSON.stringify({ status }) }),
  addProjectFollowup: (id: number, payload: Record<string, any>) =>
    request(`/project-suggestions/${id}/followups`, { method: 'POST', body: JSON.stringify(payload) }),
  getProjectFollowups: (id: number) => request(`/project-suggestions/${id}/followups`),
  getImportRecords: () => request('/import-records'),
  uploadImport: (payload: { file: File; importType: string; objectType?: string; buildingId?: number; enterpriseId?: number }) => {
    const formData = new FormData()
    formData.append('file', payload.file)
    formData.append('importType', payload.importType)
    if (payload.objectType) formData.append('objectType', payload.objectType)
    if (payload.buildingId) formData.append('buildingId', String(payload.buildingId))
    if (payload.enterpriseId) formData.append('enterpriseId', String(payload.enterpriseId))
    return request('/imports/upload', { method: 'POST', body: formData })
  },
  getImportErrors: (id: number) => request(`/imports/${id}/errors`),
  runQualityCheck: (id: number) => request(`/imports/${id}/quality-check`, { method: 'POST' }),
  getQualityChecks: () => request('/data-quality/checks'),
  getQualityIssues: () => request('/data-quality/issues'),
  getDataQualitySummary: () => request('/data-quality/summary'),
  updateQualityIssueStatus: (id: number, status: string) => request(`/data-quality/issues/${id}/status`, { method: 'PUT', body: JSON.stringify({ status }) }),
  downloadImportTemplate: (type: string) => saveBlob(`/imports/templates/${type}`, `导入模板-${type}.xlsx`),
  exportImportRecords: () => saveBlob('/import-records/export', '导入记录.xlsx'),
  exportQualityIssues: () => saveBlob('/data-quality/issues/export', '质检问题.xlsx'),
  generateQualityReport: () => saveBlob('/data-quality/report', '数据质量报告.xlsx', { method: 'POST' }),
  getBuildingProfiles: () => request('/profiles/buildings'),
  getEnterpriseProfiles: () => request('/profiles/enterprises'),
  getCarbonFactors: () => request('/carbon-factors'),
  getUsers: () => request('/users'),
  getRoles: () => request('/roles'),
  getDictionaries: () => request('/dictionaries'),
  createResource: (resource: string, payload: Record<string, any>) => request(`/${resource}`, { method: 'POST', body: JSON.stringify(payload) }),
  updateResource: (resource: string, id: number, payload: Record<string, any>) => request(`/${resource}/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteResource: (resource: string, id: number) => request(`/${resource}/${id}`, { method: 'DELETE' }),
  runResourceAction: (resource: string, action: string, ids: number[]) => request(`/${resource}/actions/${action}`, { method: 'POST', body: JSON.stringify({ ids }) }),
  exportResource: (resource: string) => saveBlob(`/export/${resource}`, `${resource}.xlsx`),
  confirmAlert: (id: number) => request(`/alerts/${id}/confirm`, { method: 'POST' }),
  batchConfirmAlerts: (ids: number[]) => request('/alerts/batch-confirm', { method: 'POST', body: JSON.stringify({ ids }) }),
  exportRectificationList: () => saveBlob('/alerts/rectification-list/export', '整改清单.xlsx'),
  resetPassword: (id: number, password: string) => request(`/users/${id}/reset-password`, { method: 'POST', body: JSON.stringify({ password }) }),
  getRoleMenus: (id: number) => request(`/roles/${id}/menus`),
  updateRoleMenus: (id: number, menuIds: number[]) => request(`/roles/${id}/menus`, { method: 'PUT', body: JSON.stringify({ menuIds }) }),
  getDictionaryItems: (id: number) => request(`/dictionaries/${id}/items`),
  createDictionaryItem: (id: number, payload: Record<string, any>) => request(`/dictionaries/${id}/items`, { method: 'POST', body: JSON.stringify(payload) }),
  updateDictionaryItem: (id: number, itemId: number, payload: Record<string, any>) => request(`/dictionaries/${id}/items/${itemId}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteDictionaryItem: (id: number, itemId: number) => request(`/dictionaries/${id}/items/${itemId}`, { method: 'DELETE' })
}
