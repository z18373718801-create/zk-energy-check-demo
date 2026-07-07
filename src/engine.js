export function getObject(store, objectType, objectId) {
  return objectType === "building"
    ? store.buildings.find((item) => item.id === objectId)
    : store.enterprises.find((item) => item.id === objectId);
}

export function getObjectPoints(store, objectType, objectId) {
  const deviceIds = store.devices
    .filter((device) => device.objectType === objectType && device.objectId === objectId)
    .map((device) => device.id);
  return store.measurePoints.filter((point) => deviceIds.includes(point.deviceId));
}

export function rowsForObject(store, objectType, objectId, energyType) {
  const pointCodes = getObjectPoints(store, objectType, objectId)
    .filter((point) => !energyType || point.energyType === energyType)
    .map((point) => point.code);
  return store.energyData.filter((row) => pointCodes.includes(row.pointCode));
}

export function sum(rows) {
  return Number(rows.reduce((total, row) => total + Number(row.value || 0), 0).toFixed(2));
}

export function groupByDay(rows) {
  const map = new Map();
  rows.forEach((row) => {
    const day = row.time.slice(0, 10);
    map.set(day, (map.get(day) || 0) + Number(row.value || 0));
  });
  return [...map.entries()].map(([date, value]) => ({ date, value: Number(value.toFixed(2)) }));
}

export function groupByMonth(rows) {
  const map = new Map();
  rows.forEach((row) => {
    const month = row.time.slice(0, 7);
    map.set(month, (map.get(month) || 0) + Number(row.value || 0));
  });
  return [...map.entries()].map(([month, value]) => ({ month, value: Number(value.toFixed(2)) }));
}

export function nightRatio(rows) {
  const total = sum(rows);
  if (!total) return 0;
  const night = rows.filter((row) => {
    const hour = Number(row.time.slice(11, 13));
    return hour >= 22 || hour < 6;
  });
  return Number((sum(night) / total).toFixed(4));
}

export function weekendRatio(rows) {
  const byDay = groupByDay(rows);
  const weekends = [];
  const workdays = [];
  byDay.forEach((row) => {
    const day = new Date(`${row.date}T00:00:00+08:00`).getDay();
    if (day === 0 || day === 6) weekends.push(row.value);
    else workdays.push(row.value);
  });
  const weekendAvg = weekends.length ? weekends.reduce((a, b) => a + b, 0) / weekends.length : 0;
  const workdayAvg = workdays.length ? workdays.reduce((a, b) => a + b, 0) / workdays.length : 0;
  return workdayAvg ? Number((weekendAvg / workdayAvg).toFixed(4)) : 0;
}

export function dataQuality(store, objectType, objectId) {
  const rows = rowsForObject(store, objectType, objectId);
  const points = getObjectPoints(store, objectType, objectId);
  const duplicated = new Set();
  const seen = new Set();
  let negatives = 0;
  rows.forEach((row) => {
    if (Number(row.value) < 0) negatives += 1;
    const key = `${row.pointCode}:${row.time}`;
    if (seen.has(key)) duplicated.add(key);
    seen.add(key);
  });
  const expected = Math.max(points.length * 24 * 30, 1);
  const completeness = Math.min(rows.length / expected, 1);
  let score = Math.round(100 * completeness - duplicated.size * 2 - negatives * 3);
  score = Math.max(0, Math.min(100, score));
  const grade = score >= 90 ? "A" : score >= 80 ? "B" : score >= 65 ? "C" : score >= 45 ? "D" : "E";
  return {
    grade,
    score,
    rows: rows.length,
    points: points.length,
    duplicated: duplicated.size,
    negatives,
    completeness: Number(completeness.toFixed(2))
  };
}

export function carbonEmission(store, rows) {
  const byType = {};
  rows.forEach((row) => {
    byType[row.energyType] = (byType[row.energyType] || 0) + Number(row.value || 0);
  });
  return Number(Object.entries(byType).reduce((total, [type, value]) => {
    const factor = store.carbonFactors.find((item) => item.energyType === type)?.factor || 0;
    return total + value * factor;
  }, 0).toFixed(2));
}

export function profile(store, objectType, objectId) {
  const object = getObject(store, objectType, objectId);
  const electricRows = rowsForObject(store, objectType, objectId, "电");
  const waterRows = rowsForObject(store, objectType, objectId, "水");
  const allRows = rowsForObject(store, objectType, objectId);
  const quality = dataQuality(store, objectType, objectId);
  const totalElectricity = sum(electricRows);
  const totalWater = sum(waterRows);
  const night = nightRatio(electricRows);
  const weekend = weekendRatio(electricRows);
  const carbon = carbonEmission(store, allRows);
  const intensity = objectType === "building"
    ? totalElectricity / Math.max(Number(object?.area || 1), 1)
    : totalElectricity / Math.max(Number(object?.annualOutputValue || 1), 1);
  const baseScore = quality.score * 0.2;
  const intensityScore = Math.max(0, 100 - intensity) * 0.25;
  const nightScore = Math.max(0, 100 - night * 180) * 0.2;
  const weekendScore = Math.max(0, 100 - weekend * 80) * 0.15;
  const carbonScore = Math.max(0, 100 - carbon / 10000) * 0.2;
  const score = Math.round(baseScore + intensityScore + nightScore + weekendScore + carbonScore);
  const grade = score >= 90 ? "A" : score >= 80 ? "B" : score >= 70 ? "C" : score >= 60 ? "D" : "E";
  return {
    object,
    objectType,
    totalElectricity,
    totalWater,
    carbon,
    quality,
    nightRatio: night,
    weekendRatio: weekend,
    intensity: Number(intensity.toFixed(2)),
    intensityLabel: objectType === "building" ? "单位面积电耗" : "单位产值电耗",
    score,
    grade,
    electricityTrend: groupByDay(electricRows),
    waterTrend: groupByDay(waterRows)
  };
}

export function runDiagnosis(store, task) {
  const objectType = task.objectType;
  const objectId = task.objectId;
  const object = getObject(store, objectType, objectId);
  const electricRows = rowsForObject(store, objectType, objectId, "电");
  const waterRows = rowsForObject(store, objectType, objectId, "水");
  const prof = profile(store, objectType, objectId);
  const alerts = [];
  const push = (ruleCode, type, level, basis, suggestion) => {
    const rule = store.rules.find((item) => item.code === ruleCode);
    alerts.push({
      id: `alert_${Date.now()}_${alerts.length}`,
      taskId: task.id,
      code: `AL-${task.id.slice(-4)}-${String(alerts.length + 1).padStart(2, "0")}`,
      type,
      ruleCode,
      ruleName: rule?.name || ruleCode,
      objectName: object?.name || "-",
      happenedAt: task.endDate,
      level,
      basis,
      suggestion,
      status: "未处理"
    });
  };

  if (prof.nightRatio > 0.25) {
    push("E01", "用电", "中等", `夜间用电占比达到 ${(prof.nightRatio * 100).toFixed(1)}%，高于25%阈值。`, "建议核查空调、照明或其他设备是否存在非工作时段运行，并设置自动关停策略。");
  }
  if (prof.weekendRatio > 0.7) {
    push("E02", "用电", "中等", `周末日均用电/工作日日均用电为 ${(prof.weekendRatio * 100).toFixed(1)}%，高于70%阈值。`, "建议核查周末值班区域、特殊设备和空调照明运行模式。");
  }
  const byDay = groupByDay(electricRows);
  const avg = byDay.reduce((total, row) => total + row.value, 0) / Math.max(byDay.length, 1);
  const peak = byDay.reduce((max, row) => row.value > max.value ? row : max, byDay[0] || { value: 0, date: "-" });
  if (peak.value > avg * 1.3) {
    push("E03", "用电", "一般", `${peak.date}用电量为${peak.value.toFixed(1)}kWh，高于周期均值30%以上。`, "建议结合排班、天气、活动安排和采集质量复核突增原因。");
  }
  if (waterRows.length) {
    const nights = waterRows.filter((row) => {
      const hour = Number(row.time.slice(11, 13));
      return hour >= 0 && hour < 5;
    });
    const nightDays = groupByDay(nights).filter((row) => row.value > 0);
    if (nightDays.length >= 3) {
      push("W01", "用水", "严重", `发现${nightDays.length}天夜间水表持续走数。`, "建议开展漏水排查，必要时增加分区水表或部署漏损监测。");
    }
  }
  if (objectType === "building" && prof.intensity > 80) {
    push("B01", "建筑", "中等", `单位面积电耗为${prof.intensity}kWh/m2，高于80kWh/m2参考阈值。`, "建议开展建筑节能专项诊断，重点关注空调、照明和设备待机能耗。");
  }
  if (objectType === "enterprise" && prof.nightRatio > 0.35) {
    push("C01", "企业", "中等", `夜间基荷占比达到${(prof.nightRatio * 100).toFixed(1)}%。`, "建议排查空压机、冷却系统、待机设备和夜班生产安排。");
  }
  if (objectType === "enterprise" && prof.intensity > 300) {
    push("C02", "企业", "中等", `单位产值电耗为${prof.intensity}kWh/万元，高于300kWh/万元参考阈值。`, "建议分析生产设备和工艺能耗，形成企业节能诊断项目清单。");
  }

  return alerts;
}

export function suggestionFromAlert(alert, objectType) {
  const map = {
    E01: ["非工作时段用电优化项目", "空调/照明", "控制策略", "中", "高"],
    E02: ["周末低能耗运行策略项目", "空调/照明", "管理优化", "低", "中"],
    E03: ["用电突增专项复核", "配电系统", "运维排查", "低", "中"],
    W01: ["水管网漏损治理项目", "水管网", "运维排查", "中", "高"],
    B01: ["建筑综合节能诊断项目", "建筑", "专项诊断", "中", "高"],
    C01: ["空压站与夜间基荷专项诊断", "空压站", "专项诊断", "中", "高"],
    C02: ["企业工艺与重点设备节能诊断", "生产设备", "专项诊断", "中", "高"]
  };
  const [name, type, measure, investment, potential] = map[alert.ruleCode] || ["节能优化建议", objectType === "building" ? "建筑" : "企业", "专项诊断", "中", "中"];
  return {
    id: `sug_${Date.now()}_${alert.id}`,
    sourceAlertId: alert.id,
    projectName: name,
    objectName: alert.objectName,
    projectType: type,
    measure,
    investment,
    potential,
    partner: "待定",
    mode: "技术服务",
    priority: potential === "高" ? "高" : "中",
    status: "待沟通"
  };
}
