# 振坤AI能效体检与智能诊断咨询系统 初版原型

这是根据项目业务背景和开发任务书生成的演示系统代码。

当前目录同时保留两套实现：

- `backend` + `frontend`：正式技术栈迁移版，Spring Boot + Vue 3 + Element Plus + ECharts。
- `src` + `public`：早期零依赖原型，便于无 Maven、无前端依赖时快速演示。

## 已覆盖的业务闭环

- 客户、建筑、企业建档
- 设备台账与测点管理
- CSV 能耗数据导入与基础校验
- 首页概览
- 用电、用水趋势分析
- 数据质量评分
- 规则诊断
- 异常问题清单
- 建筑能效分析 / 企业能碳基线分析
- 节能项目建议自动生成
- 诊断报告在线预览与打印/PDF导出
- 诊断规则与碳排因子配置

## 正式技术栈版本

### 技术栈

- 后端：Spring Boot 2.7、Java 11、Spring Web、Bean Validation、Springdoc OpenAPI、Apache POI
- 前端：Vue 3、Vite、Element Plus、ECharts、Axios
- 当前数据存储：内存演示数据
- 后续生产化建议：迁移到 MySQL 8 + JPA/MyBatis Plus
- MySQL 初版表结构：[docs/mysql-schema.sql](docs/mysql-schema.sql)

### 后端启动

运行前需要：

- JDK 11+
- Maven 3.9+

```bash
cd backend
mvn spring-boot:run
```

默认地址：

```text
http://127.0.0.1:8080
```

Swagger：

```text
http://127.0.0.1:8080/swagger-ui.html
```

### 前端启动

```bash
cd frontend
npm install
npm run dev
```

默认地址：

```text
http://127.0.0.1:5173
```

Vite 已配置 `/api` 代理到后端 `http://127.0.0.1:8080`。

## 原型版本快速启动

```bash
cd ..
npm run dev
```

浏览器访问：

```text
http://localhost:5173
```

如需更换端口：

```bash
PORT=5180 npm run dev
```

## 演示流程

1. 打开首页概览，查看客户、建筑、企业、设备、测点、能耗和异常概览。
2. 进入项目管理下的客户管理、建筑管理、企业管理，查看或新增服务对象。
3. 进入设备台账和测点管理，确认设备与测点关系。
4. 进入数据导入，粘贴 CSV 数据并导入。
5. 进入能效分析，选择建筑或企业，查看日趋势、月趋势、数据质量、夜间和周末用电指标。
6. 进入综合诊断，创建并运行诊断任务。
7. 查看异常问题清单和自动生成的项目建议。
8. 点击生成报告，在报告中心预览并使用浏览器打印为 PDF。

## 内置规则

当前已内置诊断规则：

- E01 夜间用电异常
- E02 周末用电异常
- E03 当日用电突增
- W01 夜间最小流量异常
- B01 单位面积电耗偏高
- C01 夜间基荷偏高
- C02 单位产值能耗偏高

后续可以继续补齐任务书要求的 23 条规则，并将阈值迁移到数据库配置。

## 目录结构

```text
energy-check
├── public
│   ├── index.html
│   ├── styles.css
│   └── app.js
├── src
│   ├── server.js
│   ├── seed.js
│   └── engine.js
├── data
│   └── energy-data-template.csv
├── docs
│   └── api.md
└── package.json
```

## 当前技术说明

当前版本所有数据保存在内存中，重启服务后会恢复到内置演示数据。它适合做需求确认、页面演示和规则逻辑验证，不是生产版本。

推荐下一阶段迁移方向：

- 前端迁移到 Vue 3 + Element Plus + ECharts
- 后端迁移到 Spring Boot
- 数据库接入 MySQL 8
- 登录权限接入 JWT + RBAC
- Excel 解析接入 EasyExcel 或 Apache POI
- PDF 导出接入 Playwright PDF
