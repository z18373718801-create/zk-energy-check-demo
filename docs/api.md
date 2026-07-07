# API 初版说明

## 通用 CRUD

```text
GET    /api/collection/{name}
POST   /api/collection/{name}
PUT    /api/collection/{name}/{id}
DELETE /api/collection/{name}/{id}
```

支持的集合：

- customers
- buildings
- enterprises
- devices
- measurePoints
- rules
- carbonFactors
- checkTasks
- alerts
- suggestions
- reports

## 驾驶舱

```text
GET /api/dashboard
```

返回客户数量、建筑数量、企业数量、设备数量、测点数量、周期能耗、异常数量、趋势和排名。

## 数据导入

```text
POST /api/import/energy-data
GET  /api/import/template/energy-data
```

导入字段：

```text
测点编码,数据时间,数据值,单位,能源类型,数据粒度
```

## 能耗分析

```text
GET /api/analysis/energy?objectType=building&objectId=bld_teaching_1&energyType=电
```

返回日趋势、月趋势、总量、数据质量和能源画像摘要。

## 能源画像

```text
GET /api/profile?objectType=building&objectId=bld_teaching_1
GET /api/profile?objectType=enterprise&objectId=ent_machine
```

## 规则体检

```text
POST /api/check-tasks
POST /api/check-tasks/{id}/run
```

运行后生成异常问题清单和节能项目建议。

## 报告

```text
POST /api/reports
GET  /api/collection/reports
```

报告当前为在线 HTML 预览，可通过浏览器打印导出 PDF。
