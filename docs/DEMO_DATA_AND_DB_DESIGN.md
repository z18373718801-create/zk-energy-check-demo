# 振坤 AI 能效体检系统 Demo 数据与数据库设计

## 数据库表清单

当前 Flyway 会在干净 MySQL/MariaDB 库中创建 36 张业务表：

- 字典与权限：`dict_type`、`dict_item`、`sys_user`、`sys_role`、`sys_user_role`、`sys_menu`、`sys_role_menu`、`operation_log`
- 基础档案：`customer`、`building`、`enterprise`
- 设备与测点：`device`、`measure_point`
- 数据导入与质检：`file_resource`、`import_record`、`import_error`、`data_quality_check`、`data_quality_issue`
- 能耗数据：`energy_data`、`energy_daily_stat`、`energy_monthly_stat`、`enterprise_production_data`
- AI 能效体检：`diagnosis_rule`、`check_task`、`check_result`、`check_rule_hit`、`diagnosis_alert`
- 能源画像：`energy_profile`、`energy_profile_metric`、`energy_profile_conclusion`
- 报告与项目建议：`report_record`、`report_section`、`project_suggestion`、`project_followup`
- 碳因子：`carbon_factor`

## 核心表关系

`customer` 是业务对象的上层档案，`building.customer_id` 和 `enterprise.customer_id` 关联客户。`device` 通过 `object_type + building_id/enterprise_id` 绑定建筑或企业，`measure_point.device_id` 绑定设备。

`energy_data` 保存小时级原始能耗数据，并通过 `measure_point_id`、`building_id`、`enterprise_id` 关联测点和对象；`energy_daily_stat`、`energy_monthly_stat` 分别保存日统计和月统计，用于驾驶舱、趋势、排行和画像。

`import_record` 记录导入批次，`import_error` 记录导入错误；`data_quality_check` 和 `data_quality_issue` 记录质检结果。`check_task` 是体检任务，`check_result` 保存任务评分，`check_rule_hit` 保存命中规则，`diagnosis_alert` 保存异常告警。

`energy_profile` 聚合建筑/企业画像，`energy_profile_metric` 保存画像指标，`energy_profile_conclusion` 保存画像结论。`report_record` 和 `report_section` 保存报告及章节，`project_suggestion` 和 `project_followup` 保存项目建议和跟进。

## 模拟数据生成逻辑

模拟数据由 Flyway SQL 与 Java migration 共同生成：

- `V1__schema.sql`、`V2__seed_static_data.sql` 保留早期基础结构和静态数据。
- `V4__formal_schema.sql` 创建正式业务表，统一使用 `BIGINT AUTO_INCREMENT`、`deleted`、`created_at`、`updated_at`。
- `V5__seed_formal_data.java`、`V6__seed_p0_import_quality_analysis.java`、`V7__fix_p0_energy_seed_point.java`、`V8__seed_full_table_demo_data.java` 生成可复现演示数据。

数据覆盖客户、建筑、企业、设备、测点、能耗时序、导入质检、诊断规则、体检任务、告警、画像、报告和项目建议。能耗数据包含白天高夜间低、医院基础负荷、学校周末降低、工业工作日高负荷、夜间水耗异常等业务规律。

## 各页面对应数据表

- 首页驾驶舱：`customer`、`building`、`enterprise`、`device`、`measure_point`、`energy_monthly_stat`、`energy_data`、`diagnosis_alert`、`report_record`
- 客户/建筑/企业管理：`customer`、`building`、`enterprise`
- 设备与测点：`device`、`measure_point`、`import_record`、`import_error`、`data_quality_check`、`data_quality_issue`
- 用电/用水/综合能耗分析：`energy_data`、`energy_daily_stat`、`energy_monthly_stat`、`enterprise_production_data`
- 异常问题清单：`diagnosis_alert`、`diagnosis_rule`、`check_task`
- 能源画像：`energy_profile`、`energy_profile_metric`、`energy_profile_conclusion`、`diagnosis_alert`、`project_suggestion`
- 体检任务：`check_task`、`check_result`、`check_rule_hit`
- 体检报告：`report_record`、`report_section`
- 项目建议清单：`project_suggestion`、`project_followup`、`diagnosis_alert`
- 账号权限：`sys_user`、`sys_role`、`sys_user_role`、`sys_menu`、`sys_role_menu`
- 数据字典：`dict_type`、`dict_item`
- 诊断规则设置：`diagnosis_rule`
- 碳排因子设置：`carbon_factor`

## 后端接口与前端页面对应关系

- `POST /api/auth/login`：登录页，默认账号 `admin / 123456`
- `GET /api/dashboard`：首页驾驶舱
- `GET/POST/PUT/DELETE /api/customers`：客户管理
- `GET/POST/PUT/DELETE /api/buildings`：建筑管理
- `GET/POST/PUT/DELETE /api/enterprises`：企业管理
- `GET/POST/PUT/DELETE /api/devices`、`/api/measure-points`：设备与测点
- `GET /api/analysis/*`：用电、用水、综合能耗分析
- `GET/POST/PUT/DELETE /api/rules`：诊断规则设置
- `GET/POST/PUT/DELETE /api/check-tasks`、`POST /api/check-tasks/{id}/run`：体检任务
- `GET/POST/PUT/DELETE /api/alerts`：异常问题清单
- `GET/POST/PUT/DELETE /api/reports`：体检报告
- `GET/POST/PUT/DELETE /api/project-suggestions`：项目建议清单
- `GET /api/import-records`、`POST /api/imports/upload`、`GET /api/imports/{id}/errors`、`POST /api/imports/{id}/quality-check`：数据导入与质检
- `GET /api/data-quality/checks`、`GET /api/data-quality/issues`：数据质量
- `GET /api/profiles/buildings`、`GET /api/profiles/enterprises`：能源画像
- `GET/POST/PUT/DELETE /api/carbon-factors`：碳排因子设置
- `GET/POST/PUT/DELETE /api/users`、`/api/roles`、`/api/dictionaries`：系统设置

## 当前模拟数据规模

干净库重建后的统计结果：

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
- 用户：123
- 角色：16
- 字典类型：20

## 如何重置数据库并重新生成模拟数据

Docker 环境：

```bash
cd backend
docker compose down -v
docker compose up -d mysql
./mvnw spring-boot:run
```

Windows 本地如果没有 Docker，可使用项目 `.runtime` 下的便携 MariaDB。删除 `.runtime/mysql-data` 后重新执行 `mariadb-install-db.exe`，创建 `zk_energy_check` 数据库和 `zk / zk123456` 账号，再启动后端即可触发 Flyway。

前端启动：

```bash
cd frontend
npm install
npm run dev
```

默认访问地址：

- 前端：`http://localhost:5173`
- 后端：`http://localhost:8080`
- 数据库：`localhost:3307/zk_energy_check`

## MySQL 8 兼容性说明

项目目标数据库为 MySQL 8，`backend/docker-compose.yml` 使用 `mysql:8.0`。正式 schema 使用 `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4`，字段类型主要为 `BIGINT AUTO_INCREMENT`、`VARCHAR`、`DECIMAL`、`DATE`、`DATETIME`、`TEXT`、`TINYINT`，索引、唯一约束和外键均为 MySQL 8 支持语法。

静态检查未发现 PostgreSQL、Oracle 或 MariaDB 专有语法。V1 历史表中存在字段 ``check``，已使用反引号转义，MySQL 8 支持。V4 正式表没有使用未转义的 MySQL 8 保留字作为表名或字段名。

当前机器没有 Docker，因此本轮使用便携 MariaDB 做了等价启动和 Flyway 验证；在具备 Docker 的交付机器上，仍建议执行一次 MySQL 8 容器验证：

```bash
cd backend
docker compose down -v
docker compose up -d mysql
./mvnw spring-boot:run
```

## 接口冒烟检查

后端启动后，在项目根目录执行：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/check_api_smoke.ps1
```

脚本会检查登录、驾驶舱、基础档案、设备测点、分析、异常、报告、项目建议、导入质检、画像和系统设置等关键接口。
