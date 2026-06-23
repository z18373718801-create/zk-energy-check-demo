import type {
  Alert,
  Building,
  CheckTask,
  Customer,
  Device,
  DiagnosisRule,
  Enterprise,
  MeasurePoint,
  ProjectSuggestion,
  ReportRecord
} from '@/types/domain'

export const customers: Customer[] = [
  { id: 1, name: '宁波某职业学校', type: '学校', region: '浙江省宁波市', contact: '王老师', phone: '13800010001', stage: '体检', mode: '体检' },
  { id: 2, name: '宁波市某医院', type: '医院', region: '浙江省宁波市', contact: '陈主任', phone: '13800010002', stage: '方案', mode: '托管' },
  { id: 3, name: '某工业园区', type: '园区', region: '浙江省宁波市', contact: '李经理', phone: '13800010003', stage: '初访', mode: '改造' }
]

export const buildings: Building[] = [
  { id: 1, customerId: 1, name: '第一教学楼', type: '学校教学楼', area: 12000, floors: 6, users: 1800, openTime: '07:30-21:30', acType: '分体空调', lightingType: '普通照明', metering: false, waterMeter: true, score: 78, grade: 'C' },
  { id: 2, customerId: 1, name: '图书馆', type: '公共建筑', area: 9800, floors: 5, users: 900, openTime: '08:00-22:00', acType: '多联机', lightingType: '智能照明', metering: true, waterMeter: true, score: 86, grade: 'B' },
  { id: 3, customerId: 2, name: '门诊楼', type: '医院', area: 26500, floors: 12, users: 4200, openTime: '全天', acType: '中央空调', lightingType: '混合', metering: true, waterMeter: true, score: 72, grade: 'C' },
  { id: 4, customerId: 2, name: '住院楼', type: '医院', area: 32000, floors: 16, users: 3600, openTime: '全天', acType: '中央空调', lightingType: '普通照明', metering: true, waterMeter: true, score: 68, grade: 'D' },
  { id: 5, customerId: 3, name: '园区综合办公楼', type: '办公', area: 15600, floors: 9, users: 1200, openTime: '08:30-18:00', acType: '多联机', lightingType: '智能照明', metering: true, waterMeter: true, score: 81, grade: 'B' }
]

export const enterprises: Enterprise[] = [
  { id: 1, customerId: 3, name: '宁波某机械制造有限公司', industry: '机械制造', product: '汽车零部件', outputValue: 8000, outputAmount: 120, area: 18000, employees: 320, energyTypes: ['电', '水', '压缩空气'], keyDevices: '空压机、电机、数控机床、水泵', score: 81, grade: 'B' },
  { id: 2, customerId: 3, name: '宁波某电子科技有限公司', industry: '电子', product: '控制板', outputValue: 12000, outputAmount: 260, area: 14500, employees: 460, energyTypes: ['电', '水'], keyDevices: '空调、洁净车间、贴片线', score: 76, grade: 'C' },
  { id: 3, customerId: 3, name: '宁波某食品加工有限公司', industry: '食品', product: '预制食品', outputValue: 6500, outputAmount: 80, area: 11000, employees: 210, energyTypes: ['电', '水', '气'], keyDevices: '冷库、锅炉、水泵', score: 69, grade: 'D' }
]

const deviceTypes = ['智能电表', '智能水表', '气表', '空调回路', '照明回路', '空压机', '水泵', '网关设备', '环境传感器']
export const devices: Device[] = Array.from({ length: 20 }, (_, index) => {
  const buildingMode = index < 12
  return {
    id: index + 1,
    name: `${buildingMode ? buildings[index % buildings.length].name : enterprises[index % enterprises.length].name}${deviceTypes[index % deviceTypes.length]}`,
    code: `DEV-${String(index + 1).padStart(3, '0')}`,
    type: deviceTypes[index % deviceTypes.length],
    objectType: buildingMode ? 'building' : 'enterprise',
    objectId: buildingMode ? buildings[index % buildings.length].id : enterprises[index % enterprises.length].id,
    location: buildingMode ? `${(index % 8) + 1}楼配电间` : `${(index % 5) + 1}号车间`,
    communication: index % 3 === 0 ? 'Excel' : index % 3 === 1 ? 'API' : 'MQTT',
    status: index % 6 === 0 ? '离线' : index % 5 === 0 ? '未知' : '在线'
  }
})

export const measurePoints: MeasurePoint[] = Array.from({ length: 50 }, (_, index) => ({
  id: index + 1,
  name: `${devices[index % devices.length].name}${index % 4 === 0 ? '累计电量' : index % 4 === 1 ? '瞬时功率' : index % 4 === 2 ? '累计水量' : '运行状态'}`,
  code: `POINT-${String(index + 1).padStart(3, '0')}`,
  deviceId: devices[index % devices.length].id,
  dataType: index % 4 === 3 ? '状态' : '数值',
  unit: index % 4 === 1 ? 'kW' : index % 4 === 2 ? 'm3' : index % 4 === 3 ? '-' : 'kWh',
  energyType: index % 4 === 2 ? '水' : index % 5 === 0 ? '气' : '电',
  analysis: index % 7 !== 0,
  check: index % 6 !== 0
}))

export const months = ['1月', '2月', '3月', '4月', '5月', '6月', '7月', '8月', '9月', '10月', '11月', '12月']
export const monthlyEnergy = months.map((month, index) => ({
  month,
  electricity: 72000 + index * 4100 + (index % 3) * 9000,
  water: 2100 + index * 120 + (index % 4) * 260,
  gas: 760 + index * 70,
  carbon: 42 + index * 2.8
}))

export const hourlyEnergy = Array.from({ length: 30 * 24 }, (_, index) => ({
  time: `2025-01-${String(Math.floor(index / 24) + 1).padStart(2, '0')} ${String(index % 24).padStart(2, '0')}:00`,
  electricity: 85 + Math.round(Math.sin(index / 4) * 18) + (index % 24 > 8 && index % 24 < 19 ? 60 : 8),
  water: 2.6 + Number((Math.sin(index / 6) * 0.8 + (index % 24 > 7 && index % 24 < 21 ? 2.8 : 0.4)).toFixed(1))
}))

export const diagnosisRules: DiagnosisRule[] = [
  ['E01', '夜间用电异常', '用电', '夜间用电高于基线30%以上', '30%'],
  ['E02', '周末用电异常', '用电', '周末用电接近或高于工作日均值', '70%'],
  ['E03', '当日用电突增', '用电', '当日用电高于近30日均值30%以上', '30%'],
  ['E04', '当月用电同比增长', '用电', '当月同比增长20%以上', '20%'],
  ['E05', '非开放时段用电偏高', '用电', '非开放时段用电占比高于25%', '25%'],
  ['E06', '设备连续运行过长', '用电', '状态或功率持续超过设定时长', '12小时'],
  ['E07', '测点离线', '用电', '连续6小时或1天无数据', '6小时'],
  ['E08', '数据突增突降', '用电', '超过历史均值3倍', '3倍'],
  ['W01', '夜间最小流量异常', '用水', '夜间最小流量连续3天不为零', '3天'],
  ['W02', '日用水突增', '用水', '日用水较30日均值增长50%以上', '50%'],
  ['W03', '周末用水异常', '用水', '周末用水接近工作日水平', '70%'],
  ['W04', '连续高流量', '用水', '持续高流量超过设定时长', '6小时'],
  ['W05', '总分表差额异常', '用水', '总分表差额超过20%', '20%'],
  ['B01', '单位面积电耗偏高', '建筑', '高于系统设定阈值', '85kWh/m2'],
  ['B02', '空调用能占比偏高', '建筑', '空调分项占比高于阈值', '45%'],
  ['B03', '照明用能占比偏高', '建筑', '照明分项占比高于阈值', '20%'],
  ['B04', '节假日能耗未下降', '建筑', '节假日能耗接近工作日', '80%'],
  ['B05', '水耗强度偏高', '建筑', '单位面积水耗高于阈值', '2.5m3/m2'],
  ['C01', '夜间基荷偏高', '企业', '夜间基荷长期偏高', '35%'],
  ['C02', '单位产值能耗偏高', '企业', '单位产值能耗高于阈值', '行业阈值'],
  ['C03', '单位产品能耗偏高', '企业', '单位产品能耗高于阈值', '行业阈值'],
  ['C04', '峰时用电占比偏高', '企业', '峰时用电占比高于阈值', '45%'],
  ['C05', '基础碳排强度偏高', '企业', '单位产值碳排高于阈值', '行业阈值']
].map(([code, name, category, logic, threshold]) => ({ code, name, category, logic, threshold, enabled: true }))

export const checkTasks: CheckTask[] = [
  { id: 1, name: '第一教学楼2025年能效体检', objectType: 'building', objectName: '第一教学楼', startDate: '2025-01-01', endDate: '2025-12-31', qualityGrade: 'B', score: 78, grade: 'C', status: '已完成' },
  { id: 2, name: '门诊楼中央空调用能体检', objectType: 'building', objectName: '门诊楼', startDate: '2025-01-01', endDate: '2025-12-31', qualityGrade: 'A', score: 72, grade: 'C', status: '已生成报告' },
  { id: 3, name: '机械制造企业能碳体检', objectType: 'enterprise', objectName: '宁波某机械制造有限公司', startDate: '2025-01-01', endDate: '2025-12-31', qualityGrade: 'B', score: 81, grade: 'B', status: '已完成' }
]

export const alerts: Alert[] = [
  { id: 1, code: 'ALERT-001', taskName: checkTasks[0].name, type: '用电', ruleCode: 'E01', objectName: '第一教学楼', time: '2025-06-12', level: '中等', basis: '夜间用电占比达到28%，高于25%阈值', suggestion: '核查空调、照明或其他设备非工作时段运行', status: '未处理' },
  { id: 2, code: 'ALERT-002', taskName: checkTasks[0].name, type: '用水', ruleCode: 'W01', objectName: '第一教学楼', time: '2025-06-13', level: '严重', basis: '连续3天夜间最小小时用水量大于0', suggestion: '开展水管网排查并增加分区水表', status: '已确认' },
  { id: 3, code: 'ALERT-003', taskName: checkTasks[1].name, type: '建筑', ruleCode: 'B02', objectName: '门诊楼', time: '2025-06-15', level: '中等', basis: '空调用能占比达到52%', suggestion: '开展中央空调专项诊断', status: '未处理' },
  { id: 4, code: 'ALERT-004', taskName: checkTasks[2].name, type: '企业', ruleCode: 'C01', objectName: '宁波某机械制造有限公司', time: '2025-06-16', level: '一般', basis: '夜间基荷占比达到38%', suggestion: '排查空压机、冷却系统和待机设备', status: '已确认' }
]

export const reports: ReportRecord[] = [
  { id: 1, name: '第一教学楼AI能效体检报告', type: '建筑体检报告', objectName: '第一教学楼', taskName: checkTasks[0].name, engineer: '张工', createdAt: '2025-06-17', status: '可下载' },
  { id: 2, name: '门诊楼AI能效体检报告', type: '建筑体检报告', objectName: '门诊楼', taskName: checkTasks[1].name, engineer: '陈工', createdAt: '2025-06-18', status: '待复核' },
  { id: 3, name: '机械制造企业AI能碳体检报告', type: '企业体检报告', objectName: '宁波某机械制造有限公司', taskName: checkTasks[2].name, engineer: '李工', createdAt: '2025-06-18', status: '可下载' }
]

export const projectSuggestions: ProjectSuggestion[] = [
  { id: 1, name: '教学楼空调与照明运行策略优化项目', sourceAlert: '夜间用电偏高', objectName: '第一教学楼', type: '空调运行优化', measure: '控制策略', investment: '低', potential: '中', partner: '振坤能源', mode: '技术服务', priority: '高', status: '待沟通' },
  { id: 2, name: '校园水管网漏损治理项目', sourceAlert: '夜间水耗持续异常', objectName: '第一教学楼', type: '水管网漏损治理', measure: '运维排查', investment: '中', potential: '高', partner: '振坤能源', mode: '专项服务', priority: '高', status: '已踏勘' },
  { id: 3, name: '医院中央空调AI节能专项诊断项目', sourceAlert: '空调用能占比偏高', objectName: '门诊楼', type: '中央空调专项诊断', measure: '系统优化', investment: '中', potential: '高', partner: '南京福加', mode: 'EMC', priority: '中', status: '已立项' },
  { id: 4, name: '空压站节能体检项目', sourceAlert: '企业夜间基荷偏高', objectName: '宁波某机械制造有限公司', type: '空压站专项体检', measure: '系统优化', investment: '中', potential: '中', partner: '振坤能源', mode: '技术服务', priority: '中', status: '待沟通' }
]
