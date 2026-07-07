const customers = [
  {
    id: "cus_school",
    name: "宁波某职业学校",
    type: "学校",
    region: "浙江省宁波市",
    contact: "王老师",
    phone: "13800000001",
    stage: "诊断",
    cooperation: "诊断",
    remark: "首批建筑能效诊断试点客户"
  },
  {
    id: "cus_hospital",
    name: "宁波某医院",
    type: "医院",
    region: "浙江省宁波市",
    contact: "李主任",
    phone: "13800000002",
    stage: "方案",
    cooperation: "改造",
    remark: "关注中央空调与夜间基荷"
  },
  {
    id: "cus_park",
    name: "宁波某工业园区",
    type: "园区",
    region: "浙江省宁波市",
    contact: "陈经理",
    phone: "13800000003",
    stage: "初访",
    cooperation: "托管",
    remark: "企业能碳基线分析试点"
  },
  {
    id: "cus_textile",
    name: "绍兴某纺织集团",
    type: "企业",
    region: "浙江省绍兴市",
    contact: "周经理",
    phone: "13800000004",
    stage: "诊断",
    cooperation: "改造",
    remark: "关注定型机、空压站与燃气耗用"
  },
  {
    id: "cus_mall",
    name: "宁波某商业综合体",
    type: "商业建筑",
    region: "浙江省宁波市",
    contact: "孙工",
    phone: "13800000006",
    stage: "实施",
    cooperation: "托管",
    remark: "空调与照明运行策略优化"
  }
];

const buildings = [
  {
    id: "bld_teaching_1",
    customerId: "cus_school",
    name: "第一教学楼",
    type: "学校教学楼",
    area: 12000,
    floors: 6,
    users: 1600,
    openTime: "07:30-21:30",
    acType: "分体空调",
    lightingType: "普通照明",
    hasSubMeter: false,
    hasWaterMeter: true
  },
  {
    id: "bld_library",
    customerId: "cus_school",
    name: "图书馆",
    type: "学校图书馆",
    area: 18000,
    floors: 8,
    users: 2200,
    openTime: "08:00-22:00",
    acType: "中央空调",
    lightingType: "自动照明",
    hasSubMeter: true,
    hasWaterMeter: true
  },
  {
    id: "bld_clinic",
    customerId: "cus_hospital",
    name: "门诊楼",
    type: "医院门诊",
    area: 26000,
    floors: 10,
    users: 5000,
    openTime: "全天",
    acType: "中央空调",
    lightingType: "混合",
    hasSubMeter: true,
    hasWaterMeter: true
  },
  {
    id: "bld_mall_a",
    customerId: "cus_mall",
    name: "商业综合体A座",
    type: "商业建筑",
    area: 58000,
    floors: 7,
    users: 12000,
    openTime: "09:00-22:30",
    acType: "中央空调",
    lightingType: "自动照明",
    hasSubMeter: true,
    hasWaterMeter: true
  }
];

const enterprises = [
  {
    id: "ent_machine",
    customerId: "cus_park",
    name: "宁波某机械制造有限公司",
    industry: "机械制造",
    product: "汽车零部件",
    annualOutputValue: 8000,
    annualOutput: 120,
    area: 18000,
    employees: 260,
    energies: ["电", "水", "压缩空气"],
    keyEquipment: "空压机、电机、数控机床、水泵",
    isKeyEnergyUser: false,
    hasCarbonNeed: true
  },
  {
    id: "ent_electronics",
    customerId: "cus_park",
    name: "宁波某电子科技有限公司",
    industry: "电子",
    product: "传感器模组",
    annualOutputValue: 12600,
    annualOutput: 420,
    area: 22000,
    employees: 420,
    energies: ["电", "水"],
    keyEquipment: "洁净空调、贴片线、空压机",
    isKeyEnergyUser: false,
    hasCarbonNeed: true
  },
  {
    id: "ent_textile",
    customerId: "cus_textile",
    name: "绍兴某印染有限公司",
    industry: "纺织印染",
    product: "面料定型染整",
    annualOutputValue: 15600,
    annualOutput: 980,
    area: 46000,
    employees: 620,
    energies: ["电", "水", "气", "蒸汽"],
    keyEquipment: "定型机、染缸、空压机、循环泵",
    isKeyEnergyUser: true,
    hasCarbonNeed: true
  }
];

const devices = [
  { id: "dev_e_001", name: "第一教学楼总电表", code: "DEV-E-001", type: "远传电表", objectType: "building", objectId: "bld_teaching_1", location: "一楼配电间", protocol: "Excel", onlineStatus: "未知" },
  { id: "dev_w_001", name: "第一教学楼总水表", code: "DEV-W-001", type: "远传水表", objectType: "building", objectId: "bld_teaching_1", location: "地下管井", protocol: "Excel", onlineStatus: "未知" },
  { id: "dev_e_002", name: "图书馆总电表", code: "DEV-E-002", type: "远传电表", objectType: "building", objectId: "bld_library", location: "低压配电房", protocol: "Excel", onlineStatus: "在线" },
  { id: "dev_e_003", name: "门诊楼总电表", code: "DEV-E-003", type: "远传电表", objectType: "building", objectId: "bld_clinic", location: "总配电室", protocol: "Excel", onlineStatus: "在线" },
  { id: "dev_e_101", name: "机械企业总电表", code: "DEV-E-101", type: "远传电表", objectType: "enterprise", objectId: "ent_machine", location: "厂区配电房", protocol: "Excel", onlineStatus: "未知" },
  { id: "dev_comp_101", name: "机械企业空压机", code: "DEV-COMP-101", type: "空压机", objectType: "enterprise", objectId: "ent_machine", location: "空压站", protocol: "Excel", onlineStatus: "未知" },
  { id: "dev_e_102", name: "电子企业总电表", code: "DEV-E-102", type: "远传电表", objectType: "enterprise", objectId: "ent_electronics", location: "厂区配电房", protocol: "Excel", onlineStatus: "在线" },
  { id: "dev_e_005", name: "商业A座总电表", code: "DEV-E-005", type: "远传电表", objectType: "building", objectId: "bld_mall_a", location: "变配电室", protocol: "Excel", onlineStatus: "在线" },
  { id: "dev_w_005", name: "商业A座总水表", code: "DEV-W-005", type: "远传水表", objectType: "building", objectId: "bld_mall_a", location: "地下管井", protocol: "Excel", onlineStatus: "在线" },
  { id: "dev_e_201", name: "印染企业总电表", code: "DEV-E-201", type: "远传电表", objectType: "enterprise", objectId: "ent_textile", location: "总配电房", protocol: "Excel", onlineStatus: "在线" },
  { id: "dev_g_201", name: "印染企业燃气表", code: "DEV-G-201", type: "气表", objectType: "enterprise", objectId: "ent_textile", location: "锅炉房", protocol: "Excel", onlineStatus: "在线" }
];

const measurePoints = [
  { id: "pt_e_001", name: "第一教学楼总电量", code: "POINT-E-001", deviceId: "dev_e_001", dataType: "数值", unit: "kWh", energyType: "电", inAnalysis: true, inCheck: true },
  { id: "pt_w_001", name: "第一教学楼总水量", code: "POINT-W-001", deviceId: "dev_w_001", dataType: "数值", unit: "m3", energyType: "水", inAnalysis: true, inCheck: true },
  { id: "pt_e_002", name: "图书馆总电量", code: "POINT-E-002", deviceId: "dev_e_002", dataType: "数值", unit: "kWh", energyType: "电", inAnalysis: true, inCheck: true },
  { id: "pt_e_003", name: "门诊楼总电量", code: "POINT-E-003", deviceId: "dev_e_003", dataType: "数值", unit: "kWh", energyType: "电", inAnalysis: true, inCheck: true },
  { id: "pt_e_101", name: "机械企业总电量", code: "POINT-E-101", deviceId: "dev_e_101", dataType: "数值", unit: "kWh", energyType: "电", inAnalysis: true, inCheck: true },
  { id: "pt_comp_101", name: "机械企业空压机电量", code: "POINT-COMP-101", deviceId: "dev_comp_101", dataType: "数值", unit: "kWh", energyType: "电", inAnalysis: true, inCheck: true },
  { id: "pt_e_102", name: "电子企业总电量", code: "POINT-E-102", deviceId: "dev_e_102", dataType: "数值", unit: "kWh", energyType: "电", inAnalysis: true, inCheck: true },
  { id: "pt_e_005", name: "商业A座总电量", code: "POINT-E-005", deviceId: "dev_e_005", dataType: "数值", unit: "kWh", energyType: "电", inAnalysis: true, inCheck: true },
  { id: "pt_w_005", name: "商业A座总水量", code: "POINT-W-005", deviceId: "dev_w_005", dataType: "数值", unit: "m3", energyType: "水", inAnalysis: true, inCheck: true },
  { id: "pt_e_201", name: "印染企业总电量", code: "POINT-E-201", deviceId: "dev_e_201", dataType: "数值", unit: "kWh", energyType: "电", inAnalysis: true, inCheck: true },
  { id: "pt_g_201", name: "印染企业燃气量", code: "POINT-G-201", deviceId: "dev_g_201", dataType: "数值", unit: "m3", energyType: "气", inAnalysis: true, inCheck: true }
];

const carbonFactors = [
  { id: "cf_electricity", energyType: "电", unit: "kWh", factor: 0.5703, factorUnit: "kgCO2/kWh" },
  { id: "cf_water", energyType: "水", unit: "m3", factor: 0.91, factorUnit: "kgCO2/m3" },
  { id: "cf_gas", energyType: "气", unit: "m3", factor: 2.1622, factorUnit: "kgCO2/m3" }
];

const rules = [
  { code: "E01", name: "夜间用电异常", type: "用电", threshold: "夜间占比 > 25%", severity: "中等" },
  { code: "E02", name: "周末用电异常", type: "用电", threshold: "周末/工作日 > 70%", severity: "中等" },
  { code: "E03", name: "当日用电突增", type: "用电", threshold: "当日 > 近30日均值130%", severity: "一般" },
  { code: "W01", name: "夜间最小流量异常", type: "用水", threshold: "连续3天夜间最小流量 > 0", severity: "严重" },
  { code: "B01", name: "单位面积电耗偏高", type: "建筑", threshold: "> 80 kWh/m2", severity: "中等" },
  { code: "C01", name: "夜间基荷偏高", type: "企业", threshold: "夜间占比 > 35%", severity: "中等" },
  { code: "C02", name: "单位产值能耗偏高", type: "企业", threshold: "> 300 kWh/万元", severity: "中等" }
];

function hourlySeries(pointCode, start, days, base, nightRatio, weekendBoost = 1, water = false, energyType = water ? "水" : "电", unit = water ? "m3" : "kWh") {
  const rows = [];
  const [year, month, startDay] = start.split("-").map(Number);
  const date = new Date(year, month - 1, startDay, 0, 0, 0);
  const pad = (value) => String(value).padStart(2, "0");
  const formatLocal = (value) => `${value.getFullYear()}-${pad(value.getMonth() + 1)}-${pad(value.getDate())}T${pad(value.getHours())}:00:00`;
  for (let day = 0; day < days; day += 1) {
    for (let hour = 0; hour < 24; hour += 1) {
      const current = new Date(date.getTime() + (day * 24 + hour) * 3600 * 1000);
      const weekday = current.getDay();
      const isWeekend = weekday === 0 || weekday === 6;
      const isNight = hour >= 22 || hour < 6;
      const dayLoad = base * (isWeekend ? weekendBoost : 1);
      const ratio = isNight ? nightRatio : 1;
      const wave = 1 + Math.sin((hour / 24) * Math.PI * 2) * 0.08;
      const leak = water && isNight ? 2.4 : 0;
      const value = Math.max(0, dayLoad * ratio * wave + leak);
      const time = formatLocal(current);
      rows.push({
        id: `${pointCode}_${time}`,
        pointCode,
        time,
        value: Number(value.toFixed(2)),
        unit,
        energyType,
        granularity: "小时"
      });
    }
  }
  return rows;
}

const energyData = [
  ...hourlySeries("POINT-E-001", "2026-04-01", 30, 42, 0.62, 0.78),
  ...hourlySeries("POINT-W-001", "2026-04-01", 30, 5.2, 0.18, 0.9, true),
  ...hourlySeries("POINT-E-002", "2026-04-01", 30, 58, 0.36, 0.62),
  ...hourlySeries("POINT-E-003", "2026-04-01", 30, 116, 0.76, 0.96),
  ...hourlySeries("POINT-E-101", "2026-04-01", 30, 145, 0.68, 0.88),
  ...hourlySeries("POINT-COMP-101", "2026-04-01", 30, 28, 0.82, 0.92),
  ...hourlySeries("POINT-E-102", "2026-04-01", 30, 132, 0.52, 0.84),
  ...hourlySeries("POINT-E-005", "2026-04-01", 30, 260, 0.58, 0.86),
  ...hourlySeries("POINT-W-005", "2026-04-01", 30, 9.8, 0.2, 0.88, true),
  ...hourlySeries("POINT-E-201", "2026-04-01", 30, 238, 0.7, 0.9),
  ...hourlySeries("POINT-G-201", "2026-04-01", 30, 42, 0.66, 0.84, false, "气", "m3")
];

export function createSeedStore() {
  return {
    customers: structuredClone(customers),
    buildings: structuredClone(buildings),
    enterprises: structuredClone(enterprises),
    devices: structuredClone(devices),
    measurePoints: structuredClone(measurePoints),
    energyData: structuredClone(energyData),
    rules: structuredClone(rules),
    carbonFactors: structuredClone(carbonFactors),
    checkTasks: [],
    alerts: [],
    suggestions: [],
    reports: []
  };
}
