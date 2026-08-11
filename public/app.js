const app = document.querySelector("#app");
const nav = document.querySelector("#nav");
const title = document.querySelector("#page-title");
const modal = document.querySelector("#modal");
const modalBody = document.querySelector("#modal-body");
const modalTitle = document.querySelector("#modal-title");
const modalSubmit = document.querySelector("#modal-submit");

const routes = [
  ["dashboard", "首页概览", "⌂"],
  ["customers", "客户管理", "□"],
  ["buildings", "建筑管理", "▦"],
  ["enterprises", "企业管理", "▧"],
  ["devices", "设备台账", "⚙"],
  ["points", "测点管理", "⌁"],
  ["import", "数据导入", "⇧"],
  ["analysis", "能效分析", "▤"],
  ["check", "综合诊断", "◎"],
  ["reports", "报告中心", "▣"],
  ["suggestions", "项目建议", "◆"],
  ["settings", "诊断规则配置", "⚑"]
];

const state = {
  route: "dashboard",
  data: {}
};

const schemas = {
  customers: {
    title: "客户",
    api: "customers",
    columns: [["name", "客户名称"], ["type", "客户类型"], ["region", "地区"], ["contact", "联系人"], ["stage", "服务阶段"], ["cooperation", "合作模式"]],
    fields: [
      ["name", "客户名称"], ["type", "客户类型"], ["region", "所在地区"], ["contact", "联系人"], ["phone", "联系电话"], ["stage", "服务阶段"], ["cooperation", "合作模式"], ["remark", "备注"]
    ]
  },
  buildings: {
    title: "建筑",
    api: "buildings",
    columns: [["name", "建筑名称"], ["customerId", "所属客户"], ["type", "建筑类型"], ["area", "建筑面积"], ["openTime", "开放时间"], ["acType", "空调类型"]],
    fields: [["name", "建筑名称"], ["customerId", "所属客户ID"], ["type", "建筑类型"], ["area", "建筑面积"], ["floors", "楼层数"], ["users", "使用人数"], ["openTime", "开放时间"], ["acType", "空调类型"], ["lightingType", "照明类型"]]
  },
  enterprises: {
    title: "企业",
    api: "enterprises",
    columns: [["name", "企业名称"], ["customerId", "所属客户"], ["industry", "行业"], ["product", "主要产品"], ["annualOutputValue", "年产值(万元)"], ["keyEquipment", "重点设备"]],
    fields: [["name", "企业名称"], ["customerId", "所属客户ID"], ["industry", "行业类别"], ["product", "主要产品"], ["annualOutputValue", "年产值"], ["annualOutput", "年产量"], ["area", "建筑面积"], ["employees", "员工人数"], ["keyEquipment", "重点设备"]]
  },
  devices: {
    title: "设备",
    api: "devices",
    columns: [["name", "设备名称"], ["code", "设备编号"], ["type", "设备类型"], ["objectType", "对象类型"], ["objectId", "所属对象"], ["location", "安装位置"], ["onlineStatus", "状态"]],
    fields: [["name", "设备名称"], ["code", "设备编号"], ["type", "设备类型"], ["objectType", "对象类型"], ["objectId", "所属对象ID"], ["location", "安装位置"], ["protocol", "通讯方式"], ["onlineStatus", "在线状态"]]
  },
  points: {
    title: "测点",
    api: "measurePoints",
    columns: [["name", "测点名称"], ["code", "测点编码"], ["deviceId", "所属设备"], ["dataType", "数据类型"], ["unit", "单位"], ["energyType", "能源类型"]],
    fields: [["name", "测点名称"], ["code", "测点编码"], ["deviceId", "所属设备ID"], ["dataType", "数据类型"], ["unit", "单位"], ["energyType", "能源类型"]]
  },
  rules: {
    title: "诊断规则",
    api: "rules",
    columns: [["code", "编号"], ["name", "规则名称"], ["type", "类型"], ["threshold", "阈值"], ["severity", "默认等级"]],
    fields: [["code", "编号"], ["name", "规则名称"], ["type", "类型"], ["threshold", "阈值"], ["severity", "默认等级"]]
  },
  factors: {
    title: "碳排因子",
    api: "carbonFactors",
    columns: [["energyType", "能源类型"], ["unit", "单位"], ["factor", "因子"], ["factorUnit", "因子单位"]],
    fields: [["energyType", "能源类型"], ["unit", "单位"], ["factor", "因子"], ["factorUnit", "因子单位"]]
  }
};

async function api(path, options = {}) {
  const res = await fetch(path, {
    headers: { "Content-Type": "application/json" },
    ...options
  });
  if (!res.ok) throw new Error((await res.json()).message || "请求失败");
  if (res.status === 204) return null;
  const type = res.headers.get("content-type") || "";
  return type.includes("json") ? res.json() : res.text();
}

function fmt(value, unit = "") {
  if (value === undefined || value === null || value === "") return "-";
  if (typeof value === "number") return `${value.toLocaleString("zh-CN", { maximumFractionDigits: 2 })}${unit}`;
  return Array.isArray(value) ? value.join("、") : value;
}

function badge(text, type = "") {
  return `<span class="badge ${type}">${text}</span>`;
}

function setRoute(route) {
  state.route = route;
  location.hash = route;
  render();
}

function renderNav() {
  nav.innerHTML = routes.map(([key, name, icon]) => `
    <button class="nav-button ${state.route === key ? "active" : ""}" data-route="${key}">
      <span>${icon}</span><span>${name}</span>
    </button>
  `).join("");
  nav.querySelectorAll("button").forEach((button) => {
    button.addEventListener("click", () => setRoute(button.dataset.route));
  });
}

function barChart(rows, cls = "") {
  const max = Math.max(...rows.map((row) => row.value), 1);
  return `<div class="chart">${rows.map((row) => `<div class="bar ${cls}" style="height:${Math.max(4, row.value / max * 100)}%" title="${row.date || row.month}: ${fmt(row.value)}"></div>`).join("")}</div>`;
}

function ranking(rows) {
  const max = Math.max(...rows.map((row) => row.value), 1);
  return `<div class="ranking">${rows.map((row, index) => `
    <div class="rank-row">
      <span>${index + 1}. ${row.name}</span>
      <div class="rank-track"><div class="rank-fill" style="width:${row.value / max * 100}%"></div></div>
      <strong>${fmt(row.value)}</strong>
    </div>
  `).join("")}</div>`;
}

async function loadCollections() {
  const keys = ["customers", "buildings", "enterprises", "devices", "measurePoints", "rules", "carbonFactors", "checkTasks", "alerts", "suggestions", "reports"];
  const entries = await Promise.all(keys.map(async (key) => [key, await api(`/api/collection/${key}`)]));
  state.data = Object.fromEntries(entries);
}

function customerName(id) {
  return state.data.customers?.find((item) => item.id === id)?.name || id;
}

function objectName(type, id) {
  const list = type === "building" ? state.data.buildings : state.data.enterprises;
  return list?.find((item) => item.id === id)?.name || id;
}

async function renderDashboard() {
  const data = await api("/api/dashboard");
  const cards = [
    ["客户数量", data.cards.customers, "个客户档案"],
    ["建筑数量", data.cards.buildings, "栋建筑"],
    ["企业数量", data.cards.enterprises, "家企业"],
    ["设备/测点", `${data.cards.devices}/${data.cards.points}`, "台设备 / 个测点"],
    ["周期用电量", data.cards.electricity, "kWh"],
    ["周期用水量", data.cards.water, "m3"],
    ["未处理异常", data.cards.alerts, "项风险"],
    ["报告/项目", `${data.cards.reports}/${data.cards.suggestions}`, "份报告 / 条建议"]
  ];
  app.innerHTML = `
    <div class="cards">${cards.map(([name, value, sub]) => `<article class="metric-card"><span>${name}</span><strong>${fmt(value)}</strong><small>${sub}</small></article>`).join("")}</div>
    <div class="grid-2">
      <section class="panel"><div class="panel-header"><h2>近30日用电趋势</h2>${badge("kWh")}</div>${barChart(data.electricityTrend)}</section>
      <section class="panel"><div class="panel-header"><h2>建筑能耗TOP10</h2></div>${ranking(data.buildingRanking)}</section>
    </div>
    <div class="grid-2">
      <section class="panel"><div class="panel-header"><h2>近30日用水趋势</h2>${badge("m3", "ok")}</div>${barChart(data.waterTrend, "water")}</section>
      <section class="panel"><div class="panel-header"><h2>企业能耗TOP10</h2></div>${ranking(data.enterpriseRanking)}</section>
    </div>
  `;
}

function inputField(field, value = "") {
  const [key, label] = field;
  const full = ["remark", "keyEquipment"].includes(key) ? " full" : "";
  return `<label class="${full}">${label}<input name="${key}" value="${value ?? ""}" /></label>`;
}

function openEditor(schemaKey, record = {}) {
  const schema = schemas[schemaKey];
  modalTitle.textContent = `${record.id ? "编辑" : "新增"}${schema.title}`;
  modalBody.innerHTML = schema.fields.map((field) => inputField(field, record[field[0]])).join("");
  modal.showModal();
  modalSubmit.onclick = async (event) => {
    event.preventDefault();
    const form = new FormData(modal.querySelector("form"));
    const data = Object.fromEntries(form.entries());
    for (const key of Object.keys(data)) {
      if (/area|floors|users|annual|employees|factor/.test(key)) data[key] = Number(data[key]);
    }
    if (record.id) {
      await api(`/api/collection/${schema.api}/${record.id}`, { method: "PUT", body: JSON.stringify(data) });
    } else {
      await api(`/api/collection/${schema.api}`, { method: "POST", body: JSON.stringify(data) });
    }
    modal.close();
    await render();
  };
}

async function deleteRecord(schemaKey, id) {
  const schema = schemas[schemaKey];
  await api(`/api/collection/${schema.api}/${id}`, { method: "DELETE" });
  await render();
}

function collectionTable(schemaKey, rows) {
  const schema = schemas[schemaKey];
  return `
    <div class="toolbar">
      <button class="primary" id="new-record">新增${schema.title}</button>
      <span class="spacer"></span>
      ${badge(`${rows.length} 条记录`)}
    </div>
    <section class="table-panel">
      <table>
        <thead><tr>${schema.columns.map(([, label]) => `<th>${label}</th>`).join("")}<th>操作</th></tr></thead>
        <tbody>
          ${rows.map((row) => `
            <tr>
              ${schema.columns.map(([key]) => `<td>${key === "customerId" ? customerName(row[key]) : fmt(row[key])}</td>`).join("")}
              <td class="actions">
                <button class="ghost" data-edit="${row.id}">编辑</button>
                <button class="danger" data-delete="${row.id}">删除</button>
              </td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    </section>
  `;
}

async function renderCrud(schemaKey) {
  await loadCollections();
  const rows = state.data[schemas[schemaKey].api] || [];
  app.innerHTML = collectionTable(schemaKey, rows);
  document.querySelector("#new-record").addEventListener("click", () => openEditor(schemaKey));
  document.querySelectorAll("[data-edit]").forEach((button) => {
    const record = rows.find((item) => item.id === button.dataset.edit);
    button.addEventListener("click", () => openEditor(schemaKey, record));
  });
  document.querySelectorAll("[data-delete]").forEach((button) => {
    button.addEventListener("click", () => deleteRecord(schemaKey, button.dataset.delete));
  });
}

async function renderImport() {
  app.innerHTML = `
    <section class="panel">
      <div class="panel-header"><h2>能耗数据导入</h2>${badge("CSV模板兼容")}</div>
      <p class="muted">字段：测点编码, 数据时间, 数据值, 单位, 能源类型, 数据粒度。导入后会检查测点匹配、负值和基础格式。</p>
      <textarea id="csv-input">测点编码,数据时间,数据值,单位,能源类型,数据粒度
POINT-E-001,2026-05-01T00:00:00,126.5,kWh,电,小时
POINT-W-001,2026-05-01T00:00:00,3.2,m3,水,小时</textarea>
      <div class="toolbar" style="margin-top:14px">
        <button class="primary" id="do-import">导入数据</button>
        <button class="ghost" id="download-template">下载模板</button>
        <span id="import-result" class="muted"></span>
      </div>
    </section>
  `;
  document.querySelector("#do-import").addEventListener("click", async () => {
    const result = await api("/api/import/energy-data", { method: "POST", body: JSON.stringify({ csv: document.querySelector("#csv-input").value }) });
    document.querySelector("#import-result").textContent = `成功导入 ${result.imported} 条；错误 ${result.errors.length} 条。${result.errors.join("；")}`;
  });
  document.querySelector("#download-template").addEventListener("click", () => {
    location.href = "/api/import/template/energy-data";
  });
}

function objectOptions() {
  const buildings = state.data.buildings.map((item) => `<option value="building:${item.id}">建筑 · ${item.name}</option>`).join("");
  const enterprises = state.data.enterprises.map((item) => `<option value="enterprise:${item.id}">企业 · ${item.name}</option>`).join("");
  return buildings + enterprises;
}

async function renderAnalysis() {
  await loadCollections();
  app.innerHTML = `
    <section class="panel">
      <div class="toolbar">
        <select id="analysis-object">${objectOptions()}</select>
        <select id="energy-type"><option>电</option><option>水</option></select>
        <button class="primary" id="run-analysis">查看能效分析</button>
      </div>
      <div id="analysis-result"></div>
    </section>
  `;
  async function run() {
    const [objectType, objectId] = document.querySelector("#analysis-object").value.split(":");
    const energyType = document.querySelector("#energy-type").value;
    const data = await api(`/api/analysis/energy?objectType=${objectType}&objectId=${objectId}&energyType=${energyType}`);
    document.querySelector("#analysis-result").innerHTML = `
      <div class="cards">
        <article class="metric-card"><span>总${energyType}量</span><strong>${fmt(data.total)}</strong><small>${energyType === "电" ? "kWh" : "m3"}</small></article>
        <article class="metric-card"><span>数据质量</span><strong>${data.quality.grade}</strong><small>${data.quality.score} 分</small></article>
        <article class="metric-card"><span>夜间用电占比</span><strong>${fmt(data.profile.nightRatio * 100, "%")}</strong><small>22:00-06:00</small></article>
        <article class="metric-card"><span>周末用电比</span><strong>${fmt(data.profile.weekendRatio * 100, "%")}</strong><small>周末/工作日</small></article>
      </div>
      <div class="grid-2">
        <section class="panel"><div class="panel-header"><h2>日趋势</h2></div>${barChart(data.daily, energyType === "水" ? "water" : "")}</section>
        <section class="panel"><div class="panel-header"><h2>月趋势</h2></div>${barChart(data.monthly.map((item) => ({ date: item.month, value: item.value })), energyType === "水" ? "water" : "")}</section>
      </div>
    `;
  }
  document.querySelector("#run-analysis").addEventListener("click", run);
  await run();
}

async function renderCheck() {
  await loadCollections();
  app.innerHTML = `
    <section class="panel">
      <div class="toolbar">
        <input id="task-name" value="2026年4月综合诊断" />
        <select id="check-object">${objectOptions()}</select>
        <input id="start-date" type="date" value="2026-04-01" />
        <input id="end-date" type="date" value="2026-04-30" />
        <button class="primary" id="create-task">创建并运行诊断</button>
      </div>
      <div id="check-result"></div>
    </section>
    <section class="table-panel" style="margin-top:16px">
      <div class="panel-header"><h2>诊断任务</h2>${badge(`${state.data.checkTasks.length} 条`)}</div>
      <table>
        <thead><tr><th>任务名称</th><th>对象</th><th>数据质量</th><th>评分</th><th>等级</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>${state.data.checkTasks.map((task) => `
          <tr><td>${task.name}</td><td>${objectName(task.objectType, task.objectId)}</td><td>${task.quality?.grade || "-"}</td><td>${task.score || "-"}</td><td>${task.grade || "-"}</td><td>${task.status}</td><td><button class="ghost" data-report="${task.id}">生成报告</button></td></tr>
        `).join("")}</tbody>
      </table>
    </section>
  `;
  document.querySelector("#create-task").addEventListener("click", async () => {
    const [objectType, objectId] = document.querySelector("#check-object").value.split(":");
    const task = await api("/api/check-tasks", { method: "POST", body: JSON.stringify({
      name: document.querySelector("#task-name").value,
      objectType,
      objectId,
      startDate: document.querySelector("#start-date").value,
      endDate: document.querySelector("#end-date").value
    }) });
    const result = await api(`/api/check-tasks/${task.id}/run`, { method: "POST" });
    document.querySelector("#check-result").innerHTML = renderRunResult(result);
    await loadCollections();
  });
  document.querySelectorAll("[data-report]").forEach((button) => button.addEventListener("click", async () => {
    await api("/api/reports", { method: "POST", body: JSON.stringify({ taskId: button.dataset.report }) });
    setRoute("reports");
  }));
}

function renderRunResult(result) {
  return `
    <div class="grid-3">
      <article class="metric-card"><span>综合评分</span><strong>${result.task.score}</strong><small>评级 ${result.task.grade}</small></article>
      <article class="metric-card"><span>异常问题</span><strong>${result.alerts.length}</strong><small>规则触发数</small></article>
      <article class="metric-card"><span>项目建议</span><strong>${result.suggestions.length}</strong><small>自动匹配</small></article>
    </div>
    <section class="table-panel" style="margin-top:16px">
      <h2>异常问题清单</h2>
      <table><thead><tr><th>规则</th><th>等级</th><th>判断依据</th><th>建议措施</th></tr></thead>
      <tbody>${result.alerts.map((item) => `<tr><td>${item.ruleCode} ${item.ruleName}</td><td>${badge(item.level, item.level === "严重" ? "danger" : "warn")}</td><td>${item.basis}</td><td>${item.suggestion}</td></tr>`).join("")}</tbody></table>
    </section>
  `;
}

async function renderProfiles() {
  await loadCollections();
  app.innerHTML = `
    <section class="panel">
      <div class="toolbar">
        <select id="profile-object">${objectOptions()}</select>
        <button class="primary" id="show-profile">查看能效分析</button>
      </div>
      <div id="profile-result"></div>
    </section>
  `;
  async function show() {
    const [objectType, objectId] = document.querySelector("#profile-object").value.split(":");
    const data = await api(`/api/profile?objectType=${objectType}&objectId=${objectId}`);
    document.querySelector("#profile-result").innerHTML = `
      <div class="cards">
        <article class="metric-card"><span>对象名称</span><strong>${data.object.name}</strong><small>${objectType === "building" ? data.object.type : data.object.industry}</small></article>
        <article class="metric-card"><span>能效评分</span><strong>${data.score}</strong><small>${data.grade}级</small></article>
        <article class="metric-card"><span>${data.intensityLabel}</span><strong>${data.intensity}</strong><small>${objectType === "building" ? "kWh/m2" : "kWh/万元"}</small></article>
        <article class="metric-card"><span>基础碳排</span><strong>${fmt(data.carbon)}</strong><small>kgCO2</small></article>
      </div>
      <div class="grid-2">
        <section class="panel"><div class="panel-header"><h2>用电趋势</h2></div>${barChart(data.electricityTrend)}</section>
        <section class="panel"><div class="panel-header"><h2>分析结论</h2></div>
          <p>数据质量等级为${data.quality.grade}，夜间用电占比${(data.nightRatio * 100).toFixed(1)}%，周末用电比${(data.weekendRatio * 100).toFixed(1)}%。</p>
          <p>建议围绕非工作时段运行、设备待机和分项计量补点开展后续诊断。</p>
        </section>
      </div>
    `;
  }
  document.querySelector("#show-profile").addEventListener("click", show);
  await show();
}

async function renderReports() {
  await loadCollections();
  const report = state.data.reports[0];
  if (!report) {
    app.innerHTML = `<section class="panel"><h2>暂无报告</h2><p class="muted">请先在综合诊断中创建任务并生成报告。</p></section>`;
    return;
  }
  app.innerHTML = `
    <div class="toolbar"><button class="primary" onclick="window.print()">导出PDF/打印</button>${badge(`${state.data.reports.length} 份报告`)}</div>
    <article class="report">
      <section class="report-cover">
        <p class="eyebrow">振坤AI能效体检与智能诊断咨询系统</p>
        <h2>${report.title}</h2>
        <p>客户名称：${report.customerName}</p>
        <p>报告日期：${report.createdAt}</p>
      </section>
      <section class="report-section">
        <h2>一、诊断对象说明</h2>
        <p>${report.profile.object.name}，本周期总用电量${fmt(report.profile.totalElectricity)}kWh，总用水量${fmt(report.profile.totalWater)}m3，基础碳排估算${fmt(report.profile.carbon)}kgCO2。</p>
      </section>
      <section class="report-section">
        <h2>二、数据质量评价</h2>
        <p>数据质量等级：${report.profile.quality.grade}，评分：${report.profile.quality.score}，测点数量：${report.profile.quality.points}，数据记录：${report.profile.quality.rows}。</p>
      </section>
      <section class="report-section">
        <h2>三、异常问题清单</h2>
        <table><thead><tr><th>规则</th><th>等级</th><th>判断依据</th><th>建议</th></tr></thead><tbody>
          ${report.alerts.map((item) => `<tr><td>${item.ruleCode} ${item.ruleName}</td><td>${item.level}</td><td>${item.basis}</td><td>${item.suggestion}</td></tr>`).join("")}
        </tbody></table>
      </section>
      <section class="report-section">
        <h2>四、节能项目建议</h2>
        <table><thead><tr><th>项目名称</th><th>类型</th><th>措施</th><th>潜力</th><th>状态</th></tr></thead><tbody>
          ${report.suggestions.map((item) => `<tr><td>${item.projectName}</td><td>${item.projectType}</td><td>${item.measure}</td><td>${item.potential}</td><td>${item.status}</td></tr>`).join("")}
        </tbody></table>
      </section>
      <section class="report-section">
        <h2>五、综合结论</h2>
        <p>${report.conclusion}</p>
      </section>
    </article>
  `;
}

async function renderSuggestions() {
  await loadCollections();
  app.innerHTML = `
    <section class="table-panel">
      <div class="panel-header"><h2>节能项目建议清单</h2>${badge(`${state.data.suggestions.length} 条`)}</div>
      <table><thead><tr><th>项目名称</th><th>对象</th><th>类型</th><th>措施</th><th>投资</th><th>潜力</th><th>优先级</th><th>状态</th></tr></thead>
      <tbody>${state.data.suggestions.map((item) => `<tr><td>${item.projectName}</td><td>${item.objectName}</td><td>${item.projectType}</td><td>${item.measure}</td><td>${item.investment}</td><td>${item.potential}</td><td>${item.priority}</td><td>${item.status}</td></tr>`).join("")}</tbody></table>
    </section>
  `;
}

async function renderSettings() {
  await loadCollections();
  app.innerHTML = `
    <div class="grid-2">
      <section>${collectionTable("rules", state.data.rules)}</section>
      <section>${collectionTable("factors", state.data.carbonFactors)}</section>
    </div>
  `;
  document.querySelectorAll("[data-edit]").forEach((button) => {
    const inRules = state.data.rules.find((item) => item.id === button.dataset.edit);
    const schemaKey = inRules ? "rules" : "factors";
    const record = inRules || state.data.carbonFactors.find((item) => item.id === button.dataset.edit);
    button.addEventListener("click", () => openEditor(schemaKey, record));
  });
  document.querySelectorAll("[data-delete]").forEach((button) => {
    const schemaKey = state.data.rules.find((item) => item.id === button.dataset.delete) ? "rules" : "factors";
    button.addEventListener("click", () => deleteRecord(schemaKey, button.dataset.delete));
  });
  document.querySelectorAll("#new-record").forEach((button, index) => {
    button.addEventListener("click", () => openEditor(index === 0 ? "rules" : "factors"));
  });
}

async function render() {
  renderNav();
  const route = routes.find(([key]) => key === state.route) || routes[0];
  title.textContent = route[1];
  if (state.route === "dashboard") await renderDashboard();
  else if (["customers", "buildings", "enterprises", "devices", "points"].includes(state.route)) await renderCrud(state.route);
  else if (state.route === "import") await renderImport();
  else if (state.route === "analysis") await renderAnalysis();
  else if (state.route === "check") await renderCheck();
  else if (state.route === "reports") await renderReports();
  else if (state.route === "suggestions") await renderSuggestions();
  else if (state.route === "settings") await renderSettings();
}

state.route = location.hash.replace("#", "") || "dashboard";
window.addEventListener("hashchange", () => {
  state.route = location.hash.replace("#", "") || "dashboard";
  render();
});
render();
