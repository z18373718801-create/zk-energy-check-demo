# 交付说明

## 1. 项目当前完成状态

当前 Demo 已完成数据库表设计、Flyway 自动建表、模拟业务数据生成、后端 JDBC 查询接口、前端页面接口接入和基础 CRUD 打通。登录、驾驶舱、基础档案、设备测点、数据分析、异常、画像、报告、项目建议、系统设置等页面可以通过后端接口读取数据库数据。

## 2. 技术栈

- 前端：Vue 3、Vite、Element Plus、ECharts、Pinia
- 后端：Spring Boot 2.7.18、Java 11、Spring JDBC、Flyway
- 数据库：MySQL 8，当前本机等价验证使用便携 MariaDB 10.11
- 构建工具：npm、Maven

## 3. 启动方式

数据库：

```bash
cd backend
docker compose up -d mysql
```

后端：

```bash
cd backend
./mvnw spring-boot:run
```

Windows PowerShell 如使用解压后的 Maven：

```powershell
cd backend
.\.mvn\apache-maven-3.9.9\bin\mvn.cmd spring-boot:run
```

前端：

```bash
cd frontend
npm install
npm run dev
```

## 4. 登录账号

- 用户名：`admin`
- 密码：`123456`

## 5. 数据库连接信息

- Host：`localhost`
- Port：`3307`
- Database：`zk_energy_check`
- Username：`zk`
- Password：`zk123456`
- Root password：`root123456`

`backend/src/main/resources/application.yml` 默认使用同一套连接信息，也支持通过 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` 覆盖。

## 6. 数据库表数量

当前正式业务库共 36 张表，覆盖权限、档案、设备测点、导入质检、能耗、AI 体检、画像、报告、项目建议和碳因子。

## 7. 模拟数据规模

- 客户：123
- 建筑：165
- 企业：123
- 设备：340
- 测点：690
- 小时级能耗数据：13,776
- 日统计：884
- 月统计：1,776
- 企业产值/产量：1,476
- 导入记录：146
- 导入错误：231
- 数据质量检查：143
- 质量问题：664
- 诊断规则：103
- 体检任务：143
- 体检结果：143
- 规则命中：904
- 异常告警：224
- 能源画像：163
- 体检报告：143
- 项目建议：144
- 碳因子：46

## 8. 已打通页面清单

- 登录页
- 首页驾驶舱
- 客户管理
- 建筑管理
- 企业管理
- 设备台账
- 测点管理
- 数据导入
- 用电分析
- 用水分析
- 综合能耗分析
- 异常问题清单
- 能源画像
- 体检任务
- 体检报告
- 项目建议清单
- 账号权限
- 数据字典
- 诊断规则设置
- 碳排因子设置

## 9. 已打通接口清单

- `POST /api/auth/login`
- `GET /api/dashboard`
- `GET /api/customers`
- `GET /api/buildings`
- `GET /api/enterprises`
- `GET /api/devices`
- `GET /api/measure-points`
- `GET /api/analysis/monthly`
- `GET /api/analysis/hourly`
- `GET /api/analysis/summary`
- `GET /api/analysis/trend`
- `GET /api/analysis/top`
- `GET /api/analysis/night-weekend`
- `GET /api/rules`
- `GET /api/check-tasks`
- `POST /api/check-tasks/{id}/run`
- `GET /api/alerts`
- `GET /api/reports`
- `GET /api/project-suggestions`
- `GET /api/import-records`
- `POST /api/imports/upload`
- `GET /api/imports/{id}/errors`
- `POST /api/imports/{id}/quality-check`
- `GET /api/data-quality/checks`
- `GET /api/data-quality/issues`
- `GET /api/profiles/buildings`
- `GET /api/profiles/enterprises`
- `GET /api/carbon-factors`
- `GET /api/users`
- `GET /api/roles`
- `GET /api/dictionaries`

主要业务列表同时提供 `POST`、`PUT`、`DELETE` 基础 CRUD 接口。

## 10. CRUD 支持情况

客户、建筑、企业、设备、测点、诊断规则、碳排因子、用户、角色、字典等通用列表页已接入新增、编辑、删除。删除使用 `deleted = 1` 软删除，保存后前端会重新查询后端接口刷新列表。

部分复杂业务页面，例如报告章节编辑、画像指标细项编辑、导入解析后的问题人工处理，当前以展示和 Demo 流程为主，未做完整生产级工作流。

## 11. 已知限制

- 当前数据为模拟数据，不是真实采集数据。
- 当前权限为轻量 Demo 权限，没有接入完整 RBAC 鉴权拦截。
- 当前文件上传接口为 Demo 级实现，支持 CSV/Excel 基础解析和质检流程，但不是生产级导入平台。
- 当前 AI 诊断为规则和模拟结果，不是真正大模型推理。
- 当前便携 MariaDB 已验证，Docker MySQL 8 需要在有 Docker 的机器上再执行最终确认。
- 前端通用列表的新增/编辑表单使用当前表格字段生成，适合 Demo 验收，不是生产级动态表单。

## 12. Docker 环境验证说明

当前机器没有 Docker，因此本轮使用 `.runtime` 下便携 MariaDB 10.11 做了等价验证：清空数据目录、重新初始化数据库、创建账号、启动后端，Flyway 从空库执行 `V1` 到 `V8` 并成功启动。

在 Docker 可用机器上请执行：

```bash
cd backend
docker compose down -v
docker compose up -d mysql
./mvnw spring-boot:run
```

随后执行：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/check_api_smoke.ps1
```

## 13. MariaDB 与 MySQL 8 兼容性说明

项目目标数据库仍是 MySQL 8。迁移脚本使用 InnoDB、`utf8mb4`、`BIGINT AUTO_INCREMENT`、`DATETIME`、`DECIMAL`、`TEXT`、`TINYINT`、普通索引、唯一索引和外键，均为 MySQL 8 支持语法。V1 中对字段 ``check`` 使用反引号转义，MySQL 8 支持。

静态检查未发现 PostgreSQL/Oracle 专有语法，也未发现 MariaDB 专有语法。需要注意的是，当前本机运行时 MariaDB 10.11 会触发 Flyway 关于版本支持范围的 warning，但迁移已执行成功；最终交付环境建议再用 Docker MySQL 8 跑一次 smoke。

## 14. 后续接真实数据需要替换的模块

- 替换 Flyway seed 中的模拟数据生成逻辑，改为真实客户、建筑、企业和设备测点台账。
- 对接真实采集平台或 IoT 网关，写入 `energy_data`。
- 完善导入模板校验、文件存储、导入任务队列和错误回滚。
- 将诊断规则从 Demo 阈值扩展为可配置规则引擎或 AI 诊断服务。
- 接入真实身份认证、权限拦截和审计日志。
- 完善报告生成、文件下载、项目建议流转和跟进闭环。

