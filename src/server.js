import http from "node:http";
import { readFile } from "node:fs/promises";
import { extname, join, normalize } from "node:path";
import { fileURLToPath } from "node:url";
import { createSeedStore } from "./seed.js";
import { dataQuality, groupByDay, groupByMonth, profile, rowsForObject, runDiagnosis, suggestionFromAlert, sum } from "./engine.js";

const __dirname = fileURLToPath(new URL(".", import.meta.url));
const root = normalize(join(__dirname, ".."));
const publicDir = join(root, "public");
const store = createSeedStore();
const port = Number(process.env.PORT || 5173);
const host = process.env.HOST || "127.0.0.1";

const mimeTypes = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".svg": "image/svg+xml; charset=utf-8"
};

function send(res, status, data, contentType = "application/json; charset=utf-8") {
  res.writeHead(status, { "Content-Type": contentType });
  res.end(contentType.includes("json") ? JSON.stringify(data) : data);
}

async function body(req) {
  const chunks = [];
  for await (const chunk of req) chunks.push(chunk);
  const text = Buffer.concat(chunks).toString("utf-8");
  if (!text) return {};
  try {
    return JSON.parse(text);
  } catch {
    return { raw: text };
  }
}

function parseCsv(text) {
  const rows = text.trim().split(/\r?\n/).filter(Boolean);
  const headers = parsePlainColumns(rows.shift() || "");
  return rows.map((line) => {
    const values = parsePlainColumns(line);
    return Object.fromEntries(headers.map((header, index) => [header, values[index] ?? ""]));
  });
}

function parsePlainColumns(line) {
  const commaValues = line.split(",").map((item) => item.trim());
  if (commaValues.length >= 6) return commaValues;
  const tabValues = line.split("\t").map((item) => item.trim());
  if (tabValues.length >= 6) return tabValues;
  return line.trim().split(/\s+/);
}

function collection(name) {
  const allowed = ["customers", "buildings", "enterprises", "devices", "measurePoints", "rules", "carbonFactors", "checkTasks", "alerts", "suggestions", "reports"];
  return allowed.includes(name) ? store[name] : null;
}

function enrichDashboard() {
  const electricityRows = store.energyData.filter((row) => row.energyType === "电");
  const waterRows = store.energyData.filter((row) => row.energyType === "水");
  const latestAlerts = store.alerts.filter((item) => item.status !== "已忽略");
  const buildingRanking = store.buildings.map((building) => ({
    name: building.name,
    value: sum(rowsForObject(store, "building", building.id, "电"))
  })).sort((a, b) => b.value - a.value).slice(0, 10);
  const enterpriseRanking = store.enterprises.map((enterprise) => ({
    name: enterprise.name,
    value: sum(rowsForObject(store, "enterprise", enterprise.id, "电"))
  })).sort((a, b) => b.value - a.value).slice(0, 10);
  return {
    cards: {
      customers: store.customers.length,
      buildings: store.buildings.length,
      enterprises: store.enterprises.length,
      devices: store.devices.length,
      points: store.measurePoints.length,
      electricity: sum(electricityRows),
      water: sum(waterRows),
      alerts: latestAlerts.length,
      reports: store.reports.length,
      suggestions: store.suggestions.length
    },
    electricityTrend: groupByDay(electricityRows).slice(-30),
    waterTrend: groupByDay(waterRows).slice(-30),
    buildingRanking,
    enterpriseRanking,
    alertDistribution: ["用电", "用水", "建筑", "企业"].map((type) => ({
      name: type,
      value: latestAlerts.filter((item) => item.type === type).length
    })),
    gradeDistribution: ["A", "B", "C", "D", "E"].map((grade) => ({
      name: grade,
      value: [...store.buildings.map((item) => profile(store, "building", item.id)), ...store.enterprises.map((item) => profile(store, "enterprise", item.id))]
        .filter((item) => item.grade === grade).length
    }))
  };
}

async function api(req, res, url) {
  const parts = url.pathname.split("/").filter(Boolean).slice(1);
  if (url.pathname === "/api/dashboard") return send(res, 200, enrichDashboard());
  if (url.pathname === "/api/login" && req.method === "POST") return send(res, 200, { token: "demo-token", user: { name: "系统管理员", role: "admin" } });

  if (parts[0] === "collection") {
    const items = collection(parts[1]);
    if (!items) return send(res, 404, { message: "集合不存在" });
    if (req.method === "GET") return send(res, 200, items);
    if (req.method === "POST") {
      const data = await body(req);
      const record = { id: data.id || `${parts[1]}_${Date.now()}`, ...data };
      items.unshift(record);
      return send(res, 201, record);
    }
    const id = parts[2];
    const index = items.findIndex((item) => item.id === id);
    if (index < 0) return send(res, 404, { message: "记录不存在" });
    if (req.method === "PUT") {
      items[index] = { ...items[index], ...(await body(req)) };
      return send(res, 200, items[index]);
    }
    if (req.method === "DELETE") {
      items.splice(index, 1);
      return send(res, 204, {});
    }
  }

  if (url.pathname === "/api/import/energy-data" && req.method === "POST") {
    const payload = await body(req);
    const rows = parseCsv(payload.csv || "");
    const knownPoints = new Set(store.measurePoints.map((point) => point.code));
    const imported = [];
    const errors = [];
    rows.forEach((row, index) => {
      const record = {
        id: `imp_${Date.now()}_${index}`,
        pointCode: row["测点编码"] || row.pointCode,
        time: row["数据时间"] || row.time,
        value: Number(row["数据值"] || row.value),
        unit: row["单位"] || row.unit,
        energyType: row["能源类型"] || row.energyType,
        granularity: row["数据粒度"] || row.granularity || "小时"
      };
      if (!knownPoints.has(record.pointCode)) errors.push(`第${index + 2}行测点编码不存在：${record.pointCode}`);
      else if (!record.time || Number.isNaN(record.value) || record.value < 0) errors.push(`第${index + 2}行数据格式错误`);
      else imported.push(record);
    });
    store.energyData.push(...imported);
    return send(res, 200, { imported: imported.length, errors });
  }

  if (url.pathname === "/api/import/template/energy-data") {
    return send(res, 200, "测点编码,数据时间,数据值,单位,能源类型,数据粒度\nPOINT-E-001,2026-05-01T00:00:00,120.5,kWh,电,小时\n", "text/csv; charset=utf-8");
  }

  if (url.pathname === "/api/analysis/energy") {
    const objectType = url.searchParams.get("objectType") || "building";
    const objectId = url.searchParams.get("objectId") || store.buildings[0]?.id;
    const energyType = url.searchParams.get("energyType") || "电";
    const rows = rowsForObject(store, objectType, objectId, energyType);
    return send(res, 200, {
      daily: groupByDay(rows),
      monthly: groupByMonth(rows),
      total: sum(rows),
      quality: dataQuality(store, objectType, objectId),
      profile: profile(store, objectType, objectId)
    });
  }

  if (url.pathname === "/api/profile") {
    return send(res, 200, profile(store, url.searchParams.get("objectType"), url.searchParams.get("objectId")));
  }

  if (url.pathname === "/api/check-tasks" && req.method === "POST") {
    const data = await body(req);
    const task = {
      id: `task_${Date.now()}`,
      name: data.name,
      objectType: data.objectType,
      objectId: data.objectId,
      startDate: data.startDate,
      endDate: data.endDate,
      status: "未开始",
      quality: dataQuality(store, data.objectType, data.objectId),
      score: null,
      grade: null
    };
    store.checkTasks.unshift(task);
    return send(res, 201, task);
  }

  if (parts[0] === "check-tasks" && parts[2] === "run" && req.method === "POST") {
    const task = store.checkTasks.find((item) => item.id === parts[1]);
    if (!task) return send(res, 404, { message: "任务不存在" });
    const prof = profile(store, task.objectType, task.objectId);
    const alerts = runDiagnosis(store, task);
    const suggestions = alerts.map((alert) => suggestionFromAlert(alert, task.objectType));
    store.alerts.unshift(...alerts);
    store.suggestions.unshift(...suggestions);
    task.status = "已完成";
    task.score = prof.score;
    task.grade = prof.grade;
    return send(res, 200, { task, profile: prof, alerts, suggestions });
  }

  if (url.pathname === "/api/reports" && req.method === "POST") {
    const data = await body(req);
    const task = store.checkTasks.find((item) => item.id === data.taskId);
    if (!task) return send(res, 404, { message: "任务不存在" });
    const prof = profile(store, task.objectType, task.objectId);
    const alerts = store.alerts.filter((item) => item.taskId === task.id);
    const suggestions = store.suggestions.filter((item) => alerts.some((alert) => alert.id === item.sourceAlertId));
    const report = {
      id: `report_${Date.now()}`,
      taskId: task.id,
      title: `${prof.object.name}${task.objectType === "building" ? "建筑综合诊断报告" : "企业能碳诊断报告"}`,
      customerName: store.customers.find((item) => item.id === prof.object.customerId)?.name,
      createdAt: new Date().toISOString().slice(0, 10),
      profile: prof,
      alerts,
      suggestions,
      conclusion: `本次诊断数据质量等级为${prof.quality.grade}，综合评分${prof.score}分，评级${prof.grade}。系统识别出${alerts.length}项异常风险，建议优先推进${suggestions[0]?.projectName || "运行策略优化"}。`
    };
    store.reports.unshift(report);
    return send(res, 201, report);
  }

  return send(res, 404, { message: "接口不存在" });
}

async function serveStatic(req, res, url) {
  const requested = url.pathname === "/" ? "/index.html" : url.pathname;
  const filePath = normalize(join(publicDir, requested));
  if (!filePath.startsWith(publicDir)) return send(res, 403, "Forbidden", "text/plain; charset=utf-8");
  try {
    const content = await readFile(filePath);
    send(res, 200, content, mimeTypes[extname(filePath)] || "application/octet-stream");
  } catch {
    const index = await readFile(join(publicDir, "index.html"));
    send(res, 200, index, "text/html; charset=utf-8");
  }
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host}`);
  try {
    if (url.pathname.startsWith("/api/")) await api(req, res, url);
    else await serveStatic(req, res, url);
  } catch (error) {
    console.error(error);
    send(res, 500, { message: "服务器错误", detail: error.message });
  }
});

server.listen(port, host, () => {
  console.log(`振坤AI能效体检与智能诊断咨询系统已启动：http://${host}:${port}`);
});
