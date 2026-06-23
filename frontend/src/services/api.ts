import {
  alerts,
  buildings,
  checkTasks,
  customers,
  devices,
  diagnosisRules,
  enterprises,
  hourlyEnergy,
  measurePoints,
  monthlyEnergy,
  projectSuggestions,
  reports
} from '@/mock/data'

const wait = <T>(data: T, delay = 120) => new Promise<T>((resolve) => window.setTimeout(() => resolve(data), delay))
const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api'
const ENABLE_MOCK_FALLBACK = import.meta.env.VITE_ENABLE_MOCK_FALLBACK === 'true'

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
    row.industry = pick(row, 'industry') || label('industry', row.industryCode)
    row.employees = pick(row, 'employees', 'employeeCount')
    row.energyTypes = Array.isArray(row.energyTypes) ? row.energyTypes : String(row.energyTypes || '').split(/[、,]/).filter(Boolean)
    row.grade = pick(row, 'grade', 'gradeCode')
    row.score = pick(row, 'score')
  }

  if (path.includes('/devices')) {
    row.type = pick(row, 'type') || label('deviceType', row.typeCode)
    row.objectType = label('objectType', pick(row, 'objectType'))
    row.objectId = pick(row, 'objectId', 'buildingId', 'enterpriseId')
    row.communication = pick(row, 'communication') || label('communication', row.communicationCode)
    row.status = pick(row, 'status') || label('onlineStatus', row.onlineStatusCode)
  }

  if (path.includes('/measure-points')) {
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
    row.grade = pick(row, 'grade', 'gradeCode') || 'B'
    row.qualityGrade = pick(row, 'qualityGrade', 'qualityGradeCode')
    row.score = Number(pick(row, 'score') || 78)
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

type ApiRequestOptions = RequestInit & { fallbackOnError?: boolean }

const request = async <T>(path: string, fallback: T, options: ApiRequestOptions = {}) => {
  const { fallbackOnError = ENABLE_MOCK_FALLBACK, ...fetchOptions } = options
  try {
    const isFormData = fetchOptions.body instanceof FormData
    const response = await fetch(`${API_BASE_URL}${path}`, {
      headers: isFormData
        ? { ...(fetchOptions.headers || {}) }
        : {
            'Content-Type': 'application/json',
            ...(fetchOptions.headers || {})
          },
      ...fetchOptions
    })
    if (!response.ok) {
      const text = await response.text().catch(() => '')
      throw new Error(text || `HTTP ${response.status}`)
    }
    return normalizeResponse(path, await response.json()) as T
  } catch (error) {
    console.error(`[api] request failed for ${path}`, error)
    if (!fallbackOnError) throw error
    console.warn(`[api] fallback to mock for ${path}; enable only for local UI development`, error)
    return wait(normalizeResponse(path, fallback))
  }
}

const queryString = (params: Record<string, any> = {}) => {
  const search = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') search.set(key, String(value))
  })
  const text = search.toString()
  return text ? `?${text}` : ''
}

const mutate = <T>(path: string, method: 'POST' | 'PUT' | 'DELETE', body?: Record<string, any>) =>
  request<T>(path, undefined as T, {
    method,
    body: body ? JSON.stringify(body) : undefined,
    fallbackOnError: false
  })

const dashboardFallback = {
  metrics: [
    { label: '客户数量', value: customers.length, unit: '家', trend: '+12%' },
    { label: '建筑数量', value: buildings.length, unit: '栋', trend: '+8%' },
    { label: '企业数量', value: enterprises.length, unit: '家', trend: '+5%' },
    { label: '设备数量', value: devices.length, unit: '台', trend: '+18%' },
    { label: '测点数量', value: measurePoints.length, unit: '个', trend: '+22%' },
    { label: '本月用电量', value: '78,765', unit: 'kWh', trend: '-4.3%' },
    { label: '本月用水量', value: '8,745', unit: 'm3', trend: '+2.1%' },
    { label: '异常数量', value: alerts.length, unit: '项', trend: '+6%' }
  ],
  monthlyEnergy,
  hourlyEnergy,
  alerts,
  reports,
  buildings,
  enterprises
}

const importRecordsFallback = [
  { id: 1, batchNo: 'IMP202506170001', name: '2025年第一教学楼小时能耗.xlsx', type: '能耗数据', objectName: '第一教学楼', rows: 720, success: 718, failed: 2, time: '2025-06-17 10:30', status: '导入成功' },
  { id: 2, batchNo: 'IMP202506160001', name: '园区设备台账.xlsx', type: '设备台账', objectName: '全部对象', rows: 20, success: 20, failed: 0, time: '2025-06-16 10:30', status: '导入成功' },
  { id: 3, batchNo: 'IMP202506150001', name: '测点配置补充.xlsx', type: '测点配置', objectName: '全部对象', rows: 50, success: 48, failed: 2, time: '2025-06-15 10:30', status: '待质检' }
]

const qualityChecksFallback = [
  { id: 1, checkNo: 'DQ202506170001', batchNo: 'IMP202506170001', objectName: '第一教学楼', score: 84, grade: 'B', status: '已完成', checkedAt: '2025-06-17 11:00' }
]

const qualityIssuesFallback = [
  { id: 1, code: 'DQI-001', batch: 'IMP202506170001', objectName: '第一教学楼', pointCode: 'POINT-001', type: '缺失值', level: '高', time: '2025-01-01 00:00:00', basis: '导入数据存在缺失值问题', advice: '建议补录、核查或调整测点映射', status: '待处理' }
]

const carbonFactorsFallback = [
  { id: 1, energy: '电', factor: 0.5703, unit: 'kgCO2/kWh', region: '华东区域', status: '启用' },
  { id: 2, energy: '天然气', factor: 2.1622, unit: 'kgCO2/m3', region: '全国默认', status: '启用' },
  { id: 3, energy: '水', factor: 0.168, unit: 'kgCO2/m3', region: '全国默认', status: '启用' }
]

const usersFallback = [
  { id: 1, name: 'admin', realName: '系统管理员', role: '系统管理员', phone: '13800000001', status: '启用', lastLogin: '2026-06-17 14:20' }
]

const rolesFallback = [
  { id: 1, name: '系统管理员', users: 1, menuCount: 23, permissions: '全部菜单、规则、字典、用户管理', status: '启用' }
]

const dictionariesFallback = [
  { id: 1, code: 'customer_type', name: '客户类型', values: '学校、医院、园区、企业、机关、商业建筑', itemCount: 6, status: '启用' }
]

const analysisSummaryFallback = {
  totalElectricity: 945180,
  totalWater: 104940,
  totalGas: 7560,
  comprehensiveEnergy: 775.3,
  totalCarbon: 539.1,
  energyCost: 82.4,
  unitAreaElectricity: 78.76,
  unitAreaWater: 8.745,
  unitOutputEnergy: 118.2,
  mom: -4.3,
  yoy: null,
  nightRatio: 28,
  weekendRatio: 68
}

const analysisTopFallback = [
  { name: '第一教学楼', value: 1245678 },
  { name: '门诊楼', value: 987654 },
  { name: '住院楼', value: 876543 },
  { name: '园区综合办公楼', value: 765432 },
  { name: '图书馆', value: 654321 }
]

const nightWeekendFallback = { nightRatio: 28, weekendRatio: 68, nightValue: 28700, weekendValue: 65230, totalValue: 98765 }

const profileFallback = buildings.map((item) => ({
  ...item,
  objectName: item.name,
  customerName: customers.find((customer) => customer.id === item.customerId)?.name,
  annualElectricity: 1245678,
  annualWater: 12345,
  annualCarbon: 876.5,
  nightRatio: 28,
  weekendRatio: 68,
  conclusion: '对象总体能效处于可优化区间，夜间和周末用能需要重点关注。',
  metrics: [],
  conclusions: [],
  alertCount: alerts.filter((alert) => alert.objectName === item.name).length,
  projectCount: projectSuggestions.filter((project) => project.objectName === item.name).length
}))

const enterpriseProfileFallback = enterprises.map((item) => ({
  ...item,
  objectName: item.name,
  customerName: customers.find((customer) => customer.id === item.customerId)?.name,
  annualElectricity: 1245678,
  annualWater: 12345,
  annualCarbon: 876.5,
  nightRatio: 28,
  weekendRatio: 68,
  conclusion: '对象总体能效处于可优化区间，夜间和周末用能需要重点关注。',
  metrics: [],
  conclusions: [],
  alertCount: alerts.filter((alert) => alert.objectName === item.name).length,
  projectCount: projectSuggestions.filter((project) => project.objectName === item.name).length
}))

export const api = {
  login: (username: string, password = '123456') =>
    request('/auth/login', { name: username || 'admin', role: '系统管理员', token: 'mock-token' }, {
      method: 'POST',
      body: JSON.stringify({ username, password })
    }),
  getDashboard: () => request('/dashboard', dashboardFallback),
  getCustomers: () => request('/customers', customers),
  getBuildings: () => request('/buildings', buildings),
  getEnterprises: () => request('/enterprises', enterprises),
  getDevices: () => request('/devices', devices),
  getMeasurePoints: () => request('/measure-points', measurePoints),
  getMonthlyEnergy: () => request('/analysis/monthly', monthlyEnergy),
  getHourlyEnergy: () => request('/analysis/hourly', hourlyEnergy),
  getAnalysisSummary: (params: Record<string, any>) => request(`/analysis/summary${queryString(params)}`, analysisSummaryFallback),
  getAnalysisTrend: (params: Record<string, any>) => request(`/analysis/trend${queryString(params)}`, monthlyEnergy.map((item) => ({ ...item, label: item.month, month: item.month }))),
  getAnalysisTop: (params: Record<string, any>) => request(`/analysis/top${queryString(params)}`, analysisTopFallback),
  getNightWeekend: (params: Record<string, any>) => request(`/analysis/night-weekend${queryString(params)}`, nightWeekendFallback),
  getRules: () => request('/rules', diagnosisRules),
  getCheckTasks: () => request('/check-tasks', checkTasks),
  runCheckTask: (id: number) => request(`/check-tasks/${id}/run`, { ...checkTasks.find((item) => item.id === id), status: '已完成' }, { method: 'POST' }),
  getAlerts: () => request('/alerts', alerts),
  getReports: () => request('/reports', reports),
  getProjectSuggestions: () => request('/project-suggestions', projectSuggestions),
  getImportRecords: () => request('/import-records', importRecordsFallback),
  uploadImport: (payload: { file: File; importType: string; objectType?: string; buildingId?: number; enterpriseId?: number }) => {
    const formData = new FormData()
    formData.append('file', payload.file)
    formData.append('importType', payload.importType)
    if (payload.objectType) formData.append('objectType', payload.objectType)
    if (payload.buildingId) formData.append('buildingId', String(payload.buildingId))
    if (payload.enterpriseId) formData.append('enterpriseId', String(payload.enterpriseId))
    return request('/imports/upload', { id: Date.now(), batchNo: 'IMP-DEMO', totalRows: 0, successRows: 0, failedRows: 0, status: 'success' }, { method: 'POST', body: formData, fallbackOnError: false })
  },
  getImportErrors: (id: number) => request(`/imports/${id}/errors`, []),
  runQualityCheck: (id: number) => request(`/imports/${id}/quality-check`, { id, score: 86, grade: 'B', issueCount: 1, status: '已完成' }, { method: 'POST', fallbackOnError: false }),
  getQualityChecks: () => request('/data-quality/checks', qualityChecksFallback),
  getQualityIssues: () => request('/data-quality/issues', qualityIssuesFallback),
  getBuildingProfiles: () => request('/profiles/buildings', profileFallback),
  getEnterpriseProfiles: () => request('/profiles/enterprises', enterpriseProfileFallback),
  getCarbonFactors: () => request('/carbon-factors', carbonFactorsFallback),
  getUsers: () => request('/users', usersFallback),
  getRoles: () => request('/roles', rolesFallback),
  getDictionaries: () => request('/dictionaries', dictionariesFallback),
  createResource: (resource: string, body: Record<string, any>) => mutate(`/${resource}`, 'POST', body),
  updateResource: (resource: string, id: number | string, body: Record<string, any>) => mutate(`/${resource}/${id}`, 'PUT', body),
  deleteResource: (resource: string, id: number | string) => mutate<void>(`/${resource}/${id}`, 'DELETE')
}
