package com.zkenergy.check.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MapService {
    private static final String DISPLAY_START_DATE = "2026-01-01";
    private static final String DISPLAY_START_MONTH = "2026-01";
    private static final String DISPLAY_END_DATE = "2026-06-25";
    private static final Set<String> ALLOWED_ROLE_NAMES = Set.of("系统管理员", "项目经理", "能效工程师");
    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;

    public MapService(JdbcTemplate jdbcTemplate, NamedParameterJdbcTemplate namedJdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedJdbcTemplate = namedJdbcTemplate;
    }

    public List<Map<String, Object>> list(String table, String orderBy) {
        switch (table) {
            case "customer":
                return customers();
            case "building":
                return buildings();
            case "enterprise":
                return enterprises();
            case "device":
                return devices();
            case "measure_point":
                return measurePoints();
            case "diagnosis_rule":
                return rules();
            case "check_task":
                return checkTasks();
            case "diagnosis_alert":
                return alerts();
            case "report_record":
                return reports();
            case "project_suggestion":
                return projectSuggestions();
            case "carbon_factor":
                return carbonFactors();
            case "import_record":
                return importRecords();
            case "data_quality_check":
                return dataQualityChecks();
            case "data_quality_issue":
                return dataQualityIssues();
            case "sys_user":
                return users();
            case "sys_role":
                return roles();
            case "dict_type":
                return dictionaries();
            default:
                break;
        }
        String sql = "SELECT * FROM " + table + " WHERE deleted = 0 ORDER BY " + orderBy;
        return camelizeRows(jdbcTemplate.queryForList(sql));
    }

    public Map<String, Object> get(String table, long id) {
        List<Map<String, Object>> rows = list(table, "id").stream()
                .filter(row -> String.valueOf(id).equals(String.valueOf(row.get("id"))))
                .collect(Collectors.toList());
        if (!rows.isEmpty()) {
            return rows.get(0);
        }
        String sql = "SELECT * FROM " + table + " WHERE id = ? AND deleted = 0";
        List<Map<String, Object>> rawRows = jdbcTemplate.queryForList(sql, id);
        return rawRows.isEmpty() ? null : camelize(rawRows.get(0));
    }

    public Map<String, Object> create(String table, Map<String, Object> body, List<String> allowedFields) {
        Map<String, Object> filtered = filter(table, body, allowedFields);
        if (filtered.isEmpty()) {
            throw new IllegalArgumentException("No valid fields provided.");
        }
        List<String> columns = new ArrayList<>(filtered.keySet());
        String columnSql = columns.stream().map(key -> columnName(table, key)).collect(Collectors.joining(", "));
        String valueSql = columns.stream().map(key -> ":" + key).collect(Collectors.joining(", "));
        String sql = "INSERT INTO " + table + " (" + columnSql + ") VALUES (" + valueSql + ")";
        namedJdbcTemplate.update(sql, new MapSqlParameterSource(filtered));
        Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return get(table, id == null ? 0L : id);
    }

    public Map<String, Object> update(String table, long id, Map<String, Object> body, List<String> allowedFields) {
        Map<String, Object> filtered = filter(table, body, allowedFields);
        if (!filtered.isEmpty()) {
            String setSql = filtered.keySet().stream()
                    .map(key -> columnName(table, key) + " = :" + key)
                    .collect(Collectors.joining(", "));
            filtered.put("id", id);
            namedJdbcTemplate.update("UPDATE " + table + " SET " + setSql + " WHERE id = :id AND deleted = 0", new MapSqlParameterSource(filtered));
        }
        return get(table, id);
    }

    public void delete(String table, long id) {
        jdbcTemplate.update("UPDATE " + table + " SET deleted = 1 WHERE id = ?", id);
    }

    public long count(String table) {
        Long value = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE deleted = 0", Long.class);
        return value == null ? 0L : value;
    }

    public Map<String, Object> auth(String username, String password) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT u.username, u.real_name, r.name AS role_name " +
                        "FROM sys_user u " +
                        "LEFT JOIN sys_user_role ur ON ur.user_id = u.id AND ur.deleted = 0 " +
                        "LEFT JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 " +
                        "WHERE u.username = ? AND u.password_hash = ? AND u.deleted = 0",
                username, password);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", row.get("username"));
        result.put("role", row.get("role_name"));
        result.put("token", "session-token-" + row.get("username"));
        return result;
    }

    public Map<String, Object> register(Map<String, Object> body) {
        String username = text(body.get("username"));
        String password = text(body.get("password"));
        String confirmPassword = text(body.get("confirmPassword"));
        String realName = text(body.get("realName"));
        String roleName = text(body.get("role"));
        String phone = text(body.get("phone"));
        String email = text(body.get("email"));
        if (!StringUtils.hasText(username)) {
            throw new IllegalArgumentException("用户名不能为空");
        }
        if (!StringUtils.hasText(password)) {
            throw new IllegalArgumentException("密码不能为空");
        }
        if (StringUtils.hasText(confirmPassword) && !password.equals(confirmPassword)) {
            throw new IllegalArgumentException("两次输入的密码不一致");
        }
        if (!StringUtils.hasText(realName)) {
            realName = username;
        }
        if (!StringUtils.hasText(roleName)) {
            roleName = "能效工程师";
        }
        if (!ALLOWED_ROLE_NAMES.contains(roleName)) {
            throw new IllegalArgumentException("系统角色只能选择系统管理员、项目经理或能效工程师");
        }

        Long exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE username = ? AND deleted = 0",
                Long.class,
                username);
        if (exists != null && exists > 0) {
            throw new IllegalArgumentException("用户名已存在");
        }

        List<Long> roleIds = jdbcTemplate.queryForList(
                "SELECT id FROM sys_role WHERE name = ? AND deleted = 0 ORDER BY id LIMIT 1",
                Long.class,
                roleName);
        if (roleIds.isEmpty()) {
            throw new IllegalArgumentException("所选角色不存在");
        }

        jdbcTemplate.update(
                "INSERT INTO sys_user (username, password_hash, real_name, phone, email, status_code, last_login_at, remark) " +
                        "VALUES (?, ?, ?, ?, ?, 'enabled', CURRENT_TIMESTAMP, '登录页注册账号')",
                username, password, realName, phone, email);
        Long userId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbcTemplate.update(
                "INSERT INTO sys_user_role (user_id, role_id, remark) VALUES (?, ?, '登录页注册默认角色')",
                userId, roleIds.get(0));
        return auth(username, password);
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    public List<Map<String, Object>> monthlyEnergy() {
        String endMonth = latestDataMonth();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT stat_month AS month, " +
                        "SUM(electricity) AS electricity, SUM(water) AS water, SUM(gas) AS gas, SUM(carbon) AS carbon " +
                        "FROM energy_monthly_stat WHERE deleted = 0 AND stat_month BETWEEN ? AND ? GROUP BY stat_month ORDER BY stat_month",
                DISPLAY_START_MONTH,
                endMonth);
        return camelizeRows(rows);
    }

    public List<Map<String, Object>> hourlyEnergy() {
        String endDate = latestDataDate();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT DATE_FORMAT(stat_date, '%Y-%m-%d') AS time, " +
                        "SUM(electricity) AS electricity, SUM(water) AS water, SUM(gas) AS gas " +
                        "FROM energy_daily_stat WHERE deleted = 0 " +
                        "AND stat_date <= ? " +
                        "AND stat_date >= '" + DISPLAY_START_DATE + "' " +
                        "AND stat_date >= DATE_SUB((SELECT MAX(stat_date) FROM energy_daily_stat WHERE deleted = 0 AND stat_date <= ?), INTERVAL 29 DAY) " +
                        "GROUP BY stat_date ORDER BY stat_date",
                endDate,
                endDate);
        return camelizeRows(rows);
    }

    public Map<String, Object> dashboard() {
        List<Map<String, Object>> monthly = monthlyEnergy();
        List<Map<String, Object>> alerts = list("diagnosis_alert", "id DESC");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("updateTime", latestDashboardUpdateTime());
        result.put("metrics", Arrays.asList(
                metric("客户数量", count("customer"), "家", "+12%"),
                metric("建筑数量", count("building"), "栋", "+8%"),
                metric("企业数量", count("enterprise"), "家", "+5%"),
                metric("设备数量", count("device"), "台", "+18%"),
                metric("测点数量", count("measure_point"), "个", "+22%"),
                metric("本月用电量", latestMonthTotal("electricity"), "kWh", "-4.3%"),
                metric("本月用水量", latestMonthTotal("water"), "m3", "+2.1%"),
                metric("异常数量", alerts.size(), "项", "+6%")
        ));
        result.put("monthlyEnergy", monthly);
        result.put("hourlyEnergy", hourlyEnergy());
        result.put("alerts", alerts);
        result.put("reports", list("report_record", "id DESC"));
        result.put("buildings", list("building", "id"));
        result.put("enterprises", list("enterprise", "id"));
        result.put("suggestionCount", count("project_suggestion"));
        result.put("carbonTotal", latestMonthTotal("carbon"));
        result.put("alertDistribution", grouped("SELECT type AS name, COUNT(*) AS value FROM (" +
                "SELECT CASE alert_type_code WHEN 'electricity' THEN '用电异常' WHEN 'water' THEN '用水异常' WHEN 'building' THEN '建筑异常' WHEN 'enterprise' THEN '企业异常' ELSE alert_type_code END AS type " +
                "FROM diagnosis_alert WHERE deleted = 0) t GROUP BY type ORDER BY value DESC"));
        result.put("gradeDistribution", grouped("SELECT grade_code AS name, COUNT(*) AS value FROM energy_profile WHERE deleted = 0 GROUP BY grade_code ORDER BY grade_code"));
        result.put("buildingRank", energyRank("building"));
        result.put("enterpriseRank", energyRank("enterprise"));
        return result;
    }

    public Map<String, Object> customerDetail(long customerId) {
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> customer = customers().stream()
                .filter(row -> String.valueOf(customerId).equals(String.valueOf(row.get("id"))))
                .findFirst()
                .orElse(Map.of());
        List<Map<String, Object>> customerBuildings = buildings().stream()
                .filter(row -> String.valueOf(customerId).equals(String.valueOf(row.get("customerId"))))
                .collect(Collectors.toList());
        List<Map<String, Object>> customerEnterprises = enterprises().stream()
                .filter(row -> String.valueOf(customerId).equals(String.valueOf(row.get("customerId"))))
                .collect(Collectors.toList());
        Set<String> buildingIds = customerBuildings.stream().map(row -> String.valueOf(row.get("id"))).collect(Collectors.toSet());
        Set<String> enterpriseIds = customerEnterprises.stream().map(row -> String.valueOf(row.get("id"))).collect(Collectors.toSet());
        List<Map<String, Object>> customerDevices = devices().stream()
                .filter(row -> {
                    String objectType = String.valueOf(row.get("objectType"));
                    String objectId = String.valueOf(row.get("objectId"));
                    return ("建筑".equals(objectType) || "building".equals(objectType)) && buildingIds.contains(objectId)
                            || ("企业".equals(objectType) || "enterprise".equals(objectType)) && enterpriseIds.contains(objectId);
                })
                .collect(Collectors.toList());
        Set<String> deviceIds = customerDevices.stream().map(row -> String.valueOf(row.get("id"))).collect(Collectors.toSet());
        List<Map<String, Object>> customerMeasurePoints = measurePoints().stream()
                .filter(row -> deviceIds.contains(String.valueOf(row.get("deviceId"))))
                .collect(Collectors.toList());
        result.put("customer", customer);
        result.put("buildings", customerBuildings);
        result.put("enterprises", customerEnterprises);
        result.put("devices", customerDevices);
        result.put("measurePoints", customerMeasurePoints);
        return result;
    }

    public Map<String, Object> moduleSummary(String resource) {
        switch (resource) {
            case "customers":
                return summary(
                        Arrays.asList(metric("客户总数", count("customer"), "家", "实时统计"), metric("体检阶段", countWhere("customer", "service_stage_code = 'checking'"), "家", "实时统计"), metric("方案阶段", countWhere("customer", "service_stage_code = 'proposal'"), "家", "实时统计"), metric("托管意向", countWhere("customer", "cooperation_mode_code = 'hosting'"), "家", "实时统计")),
                        grouped(dictGroupedSql("customer", "service_stage", "service_stage_code")));
            case "buildings":
                return summary(
                        Arrays.asList(metric("建筑总数", count("building"), "栋", "实时统计"), metric("总面积", sum("building", "area"), "m2", "实时统计"), metric("A级/B级", countGrade("building", "A", "B"), "栋", "画像统计"), metric("待整改", countGrade("building", "D"), "栋", "画像统计")),
                        grouped("SELECT COALESCE(grade_code, '未生成') AS name, COUNT(*) AS value FROM energy_profile WHERE deleted = 0 AND object_type = 'building' GROUP BY grade_code ORDER BY grade_code"));
            case "enterprises":
                return summary(
                        Arrays.asList(metric("企业总数", count("enterprise"), "家", "实时统计"), metric("总产值", sum("enterprise", "output_value"), "万元", "实时统计"), metric("重点设备企业", countWhere("enterprise", "is_key_energy_user = 1"), "家", "实时统计"), metric("碳服务需求", countWhere("enterprise", "has_carbon_service_demand = 1"), "家", "实时统计")),
                        grouped("SELECT COALESCE(grade_code, '未生成') AS name, COUNT(*) AS value FROM energy_profile WHERE deleted = 0 AND object_type = 'enterprise' GROUP BY grade_code ORDER BY grade_code"));
            case "devices":
                return summary(
                        Arrays.asList(metric("设备总数", count("device"), "台", "实时统计"), metric("在线设备", countWhere("device", "online_status_code = 'online'"), "台", "实时统计"), metric("离线设备", countWhere("device", "online_status_code = 'offline'"), "台", "实时统计"), metric("API/MQTT", countWhere("device", "communication_code IN ('api','mqtt')"), "台", "实时统计")),
                        grouped("SELECT CASE online_status_code WHEN 'online' THEN '在线设备' WHEN 'offline' THEN '离线设备' WHEN 'unknown' THEN '未知状态' ELSE online_status_code END AS name, COUNT(*) AS value FROM device WHERE deleted = 0 GROUP BY online_status_code ORDER BY value DESC"));
            case "measure-points":
                return summary(
                        Arrays.asList(metric("测点总数", count("measure_point"), "个", "实时统计"), metric("分析测点", countWhere("measure_point", "is_analysis_enabled = 1"), "个", "实时统计"), metric("体检测点", countWhere("measure_point", "is_check_enabled = 1"), "个", "实时统计"), metric("电类测点", countWhere("measure_point", "energy_type_code = 'electricity'"), "个", "实时统计")),
                        grouped(dictGroupedSql("measure_point", "energy_type", "energy_type_code")));
            case "users":
                return summary(
                        Arrays.asList(metric("用户总数", count("sys_user"), "人", "实时统计"), metric("启用用户", countWhere("sys_user", "status_code = 'enabled'"), "人", "实时统计"), metric("角色数量", count("sys_role"), "类", "实时统计"), metric("今日登录", countWhere("sys_user", "DATE(last_login_at) = '" + latestDataDate() + "'"), "人", "截止日统计")),
                        grouped("SELECT CASE status_code WHEN 'enabled' THEN '启用' WHEN 'disabled' THEN '停用' ELSE status_code END AS name, COUNT(*) AS value FROM sys_user WHERE deleted = 0 GROUP BY status_code"));
            case "roles":
                return summary(
                        Arrays.asList(metric("角色数量", count("sys_role"), "类", "实时统计"), metric("菜单权限", count("sys_role_menu"), "项", "实时统计"), metric("启用角色", countWhere("sys_role", "status_code = 'enabled'"), "类", "实时统计"), metric("待分配", countUnassignedRoles(), "类", "实时统计")),
                        grouped("SELECT CASE status_code WHEN 'enabled' THEN '启用' WHEN 'disabled' THEN '停用' ELSE status_code END AS name, COUNT(*) AS value FROM sys_role WHERE deleted = 0 GROUP BY status_code"));
            case "dictionaries":
                return summary(
                        Arrays.asList(metric("字典数量", count("dict_type"), "类", "实时统计"), metric("字典项", count("dict_item"), "个", "实时统计"), metric("启用", countWhere("dict_type", "status_code = 'enabled'"), "类", "实时统计"), metric("待维护", countWhere("dict_type", "status_code <> 'enabled'"), "类", "实时统计")),
                        grouped("SELECT name, (SELECT COUNT(*) FROM dict_item i WHERE i.dict_type_id = t.id AND i.deleted = 0) AS value FROM dict_type t WHERE t.deleted = 0 ORDER BY value DESC LIMIT 8"));
            case "rules":
                return summary(
                        Arrays.asList(metric("规则总数", count("diagnosis_rule"), "条", "实时统计"), metric("用电规则", countWhere("diagnosis_rule", "category_code = 'electricity'"), "条", "实时统计"), metric("用水规则", countWhere("diagnosis_rule", "category_code = 'water'"), "条", "实时统计"), metric("启用规则", countWhere("diagnosis_rule", "enabled = 1"), "条", "实时统计")),
                        grouped("SELECT CASE category_code WHEN 'electricity' THEN '用电规则' WHEN 'water' THEN '用水规则' WHEN 'building' THEN '建筑规则' WHEN 'enterprise' THEN '企业规则' ELSE category_code END AS name, COUNT(*) AS value FROM diagnosis_rule WHERE deleted = 0 GROUP BY category_code ORDER BY value DESC"));
            case "carbon-factors":
                return summary(
                        Arrays.asList(metric("因子数量", count("carbon_factor"), "项", "实时统计"), metric("启用因子", countWhere("carbon_factor", "status_code = 'enabled'"), "项", "实时统计"), metric("电力因子", scalar("SELECT COALESCE(MAX(factor_value),0) FROM carbon_factor WHERE deleted = 0 AND energy_type_code = 'electricity'"), "", "实时统计"), metric("有效口径", countWhere("carbon_factor", "status_code = 'enabled'"), "项", "实时统计")),
                        grouped("SELECT CASE energy_type_code WHEN 'electricity' THEN '电力因子' WHEN 'gas' THEN '燃气因子' WHEN 'water' THEN '水耗因子' ELSE energy_type_code END AS name, COUNT(*) AS value FROM carbon_factor WHERE deleted = 0 GROUP BY energy_type_code ORDER BY value DESC"));
            case "check-tasks":
                return summary(
                        Arrays.asList(metric("任务总数", count("check_task"), "个", "实时统计"), metric("已完成", countWhere("check_task", "status_code IN ('completed','reported')"), "个", "实时统计"), metric("已生成报告", countWhere("report_record", "check_task_id IS NOT NULL"), "个", "实时统计"), metric("平均评分", scalar("SELECT COALESCE(ROUND(AVG(score)),0) FROM check_task WHERE deleted = 0"), "分", "实时统计")),
                        grouped("SELECT COALESCE(grade_code, '未生成') AS name, COUNT(*) AS value FROM check_task WHERE deleted = 0 GROUP BY grade_code ORDER BY grade_code"));
            default:
                return summary(List.of(metric("记录数", 0, "", "实时统计")), List.of());
        }
    }

    public Map<String, Object> runCheckTask(long id) {
        jdbcTemplate.update("UPDATE check_task SET status_code = 'completed', finished_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", id);
        Map<String, Object> task = get("check_task", id);
        if (task != null) {
            Long existing = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM diagnosis_alert WHERE check_task_id = ? AND deleted = 0", Long.class, id);
            if (existing != null && existing == 0L) {
                String objectType = String.valueOf(task.get("objectType"));
                Object buildingId = "building".equals(objectType) ? task.get("buildingId") : null;
                Object enterpriseId = "enterprise".equals(objectType) ? task.get("enterpriseId") : null;
                jdbcTemplate.update("INSERT INTO diagnosis_alert (alert_no, check_task_id, rule_id, object_type, building_id, enterprise_id, alert_type_code, occurred_at, severity_code, basis, suggestion, status_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        "ALERT-RUN-" + id,
                        id,
                        1L,
                        objectType,
                        buildingId,
                        enterpriseId,
                        "electricity",
                        java.sql.Timestamp.valueOf(latestDataDate() + " 00:00:00"),
                        "medium",
                        "夜间用电占比高于系统阈值",
                        "建议核查夜间运行设备并优化非工作时段策略",
                        "pending");
            }
        }
        return task;
    }

    private List<Map<String, Object>> customers() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT id, name, " + dictLabel("customer_type", "type_code") + " AS type, CONCAT_WS('', region_province, region_city, region_district) AS region, " +
                        "contact_name AS contact, contact_phone AS phone, " + dictLabel("service_stage", "service_stage_code") + " AS stage, " +
                        dictLabel("cooperation_mode", "cooperation_mode_code") + " AS mode " +
                        "FROM customer WHERE deleted = 0 ORDER BY id"));
    }

    private List<Map<String, Object>> buildings() {
        String endDateTime = latestDataDateTime();
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT b.id, b.customer_id, c.name AS customer_name, b.name, " + dictLabel("building_type", "b.type_code") + " AS type, b.area, b.floors, b.user_count AS users, b.open_time, " +
                        "CASE b.ac_type_code WHEN 'split' THEN '分体空调' WHEN 'vrf' THEN '多联机' WHEN 'central' THEN '中央空调' ELSE b.ac_type_code END AS ac_type, " +
                        "CASE b.lighting_type_code WHEN 'normal' THEN '普通照明' WHEN 'smart' THEN '智能照明' WHEN 'mixed' THEN '混合' ELSE b.lighting_type_code END AS lighting_type, " +
                        "b.has_sub_metering AS metering, b.has_water_meter AS water_meter, " +
                        "COALESCE(p.score, 75) AS score, COALESCE(p.grade_code, 'B') AS grade " +
                        "FROM building b LEFT JOIN customer c ON c.id = b.customer_id LEFT JOIN energy_profile p ON p.id = (" +
                        "SELECT p2.id FROM energy_profile p2 WHERE p2.object_type = 'building' AND p2.building_id = b.id AND p2.deleted = 0 AND (p2.generated_at IS NULL OR p2.generated_at <= '" + endDateTime + "') ORDER BY p2.generated_at DESC, p2.id DESC LIMIT 1" +
                        ") WHERE b.deleted = 0 ORDER BY b.id"));
    }

    private List<Map<String, Object>> enterprises() {
        String endDateTime = latestDataDateTime();
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT e.id, e.customer_id, c.name AS customer_name, e.name, " + dictLabel("enterprise_industry", "e.industry_code") + " AS industry, e.product, e.output_value, e.output_amount, e.area, " +
                        "e.employee_count AS employees, e.energy_types, e.key_devices, COALESCE(p.score, 75) AS score, COALESCE(p.grade_code, 'B') AS grade " +
                        "FROM enterprise e LEFT JOIN customer c ON c.id = e.customer_id LEFT JOIN energy_profile p ON p.id = (" +
                        "SELECT p2.id FROM energy_profile p2 WHERE p2.object_type = 'enterprise' AND p2.enterprise_id = e.id AND p2.deleted = 0 AND (p2.generated_at IS NULL OR p2.generated_at <= '" + endDateTime + "') ORDER BY p2.generated_at DESC, p2.id DESC LIMIT 1" +
                        ") WHERE e.deleted = 0 ORDER BY e.id"));
    }

    private List<Map<String, Object>> devices() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT d.id, d.name, d.code, " + dictLabel("device_type", "d.type_code") + " AS type, " +
                        "CASE d.object_type WHEN 'building' THEN '建筑' WHEN 'enterprise' THEN '企业' ELSE d.object_type END AS object_type, " +
                        "COALESCE(d.building_id, d.enterprise_id) AS object_id, COALESCE(b.name, e.name) AS object_name, " +
                        "d.location, " + dictLabel("communication", "d.communication_code") + " AS communication, " +
                        "CASE d.online_status_code WHEN 'online' THEN '在线' WHEN 'offline' THEN '离线' WHEN 'unknown' THEN '未知' ELSE d.online_status_code END AS status " +
                        "FROM device d LEFT JOIN building b ON b.id = d.building_id LEFT JOIN enterprise e ON e.id = d.enterprise_id " +
                        "WHERE d.deleted = 0 ORDER BY d.id"));
    }

    private List<Map<String, Object>> measurePoints() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT mp.id, mp.name, mp.code, mp.device_id, d.name AS device_name, " +
                        "CASE mp.data_type_code WHEN 'numeric' THEN '数值' WHEN 'status' THEN '状态' ELSE mp.data_type_code END AS data_type, " +
                        "mp.unit, " + dictLabel("energy_type", "mp.energy_type_code") + " AS energy_type, " +
                        "mp.is_analysis_enabled AS analysis, mp.is_check_enabled AS `check` " +
                        "FROM measure_point mp LEFT JOIN device d ON d.id = mp.device_id WHERE mp.deleted = 0 ORDER BY mp.id"));
    }

    private List<Map<String, Object>> rules() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT id, code, name, CASE category_code WHEN 'electricity' THEN '用电' WHEN 'water' THEN '用水' WHEN 'building' THEN '建筑' WHEN 'enterprise' THEN '企业' ELSE category_code END AS category, logic_text AS logic, " +
                        "TRIM(TRAILING '.0000' FROM threshold_value) AS threshold_value, threshold_unit, " +
                        "CONCAT(TRIM(TRAILING '.0000' FROM threshold_value), threshold_unit) AS threshold, enabled " +
                        "FROM diagnosis_rule WHERE deleted = 0 ORDER BY id"));
    }

    private List<Map<String, Object>> checkTasks() {
        String endDate = latestDataDate();
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT t.id, t.task_no, t.name, t.object_type, t.building_id, t.enterprise_id, " +
                        "COALESCE(b.name, e.name) AS object_name, t.start_date, CASE WHEN t.end_date > '" + endDate + "' THEN '" + endDate + "' ELSE t.end_date END AS end_date, " +
                        "COALESCE(r.quality_grade_code, q.grade_code, 'B') AS quality_grade, t.score, t.grade_code AS grade, " +
                        "CASE t.status_code WHEN 'not_started' THEN '未开始' WHEN 'running' THEN '运行中' WHEN 'completed' THEN '已完成' WHEN 'reported' THEN '已生成报告' ELSE t.status_code END AS status " +
                        "FROM check_task t " +
                        "LEFT JOIN building b ON b.id = t.building_id " +
                        "LEFT JOIN enterprise e ON e.id = t.enterprise_id " +
                        "LEFT JOIN data_quality_check q ON q.id = t.quality_check_id " +
                        "LEFT JOIN check_result r ON r.check_task_id = t.id AND r.deleted = 0 " +
                        "WHERE t.deleted = 0 AND (t.start_date IS NULL OR t.start_date <= '" + endDate + "') ORDER BY t.id DESC"));
    }

    private List<Map<String, Object>> alerts() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT a.id, a.check_task_id, a.alert_no AS code, t.name AS task_name, " +
                        "CASE a.alert_type_code WHEN 'electricity' THEN '用电' WHEN 'water' THEN '用水' WHEN 'building' THEN '建筑' WHEN 'enterprise' THEN '企业' ELSE a.alert_type_code END AS type, " +
                        "r.code AS rule_code, COALESCE(b.name, e.name) AS object_name, DATE_FORMAT(a.occurred_at, '%Y-%m-%d') AS time, " +
                        "CASE a.severity_code WHEN 'serious' THEN '严重' WHEN 'medium' THEN '中等' WHEN 'normal' THEN '一般' ELSE a.severity_code END AS level, " +
                        "a.basis, a.suggestion, CASE a.status_code WHEN 'pending' THEN '未处理' WHEN 'confirmed' THEN '已确认' WHEN 'ignored' THEN '已忽略' ELSE a.status_code END AS status " +
                        "FROM diagnosis_alert a " +
                        "LEFT JOIN check_task t ON t.id = a.check_task_id " +
                        "LEFT JOIN diagnosis_rule r ON r.id = a.rule_id " +
                        "LEFT JOIN building b ON b.id = a.building_id " +
                        "LEFT JOIN enterprise e ON e.id = a.enterprise_id " +
                        "WHERE a.deleted = 0 ORDER BY a.id DESC"));
    }

    private List<Map<String, Object>> reports() {
        List<Map<String, Object>> rows = camelizeRows(jdbcTemplate.queryForList(
                "SELECT r.id, r.report_no, r.check_task_id, r.name, " +
                        "CASE r.type_code WHEN 'building_check' THEN '建筑体检报告' WHEN 'enterprise_check' THEN '企业体检报告' WHEN 'monthly_brief' THEN '月度能源简报' ELSE r.type_code END AS type, " +
                        "COALESCE(b.name, e.name) AS object_name, t.name AS task_name, u.real_name AS engineer, DATE_FORMAT(r.generated_at, '%Y-%m-%d') AS created_at, " +
                        "r.conclusion, CASE r.status_code WHEN 'ready' THEN '可下载' WHEN 'reviewing' THEN '待复核' WHEN 'draft' THEN '草稿' ELSE r.status_code END AS status " +
                        "FROM report_record r " +
                        "LEFT JOIN check_task t ON t.id = r.check_task_id " +
                        "LEFT JOIN building b ON b.id = r.building_id " +
                        "LEFT JOIN enterprise e ON e.id = r.enterprise_id " +
                        "LEFT JOIN sys_user u ON u.id = r.engineer_id " +
                        "WHERE r.deleted = 0 ORDER BY r.id"));
        for (Map<String, Object> row : rows) {
            row.put("sections", reportSections(row.get("id")));
        }
        return rows;
    }

    private List<Map<String, Object>> projectSuggestions() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT p.id, p.check_task_id, p.name, COALESCE(a.basis, '') AS source_alert, COALESCE(b.name, e.name) AS object_name, " +
                        "CASE p.project_type_code WHEN 'ac_optimization' THEN '空调运行优化' WHEN 'water_leakage' THEN '水管网漏损治理' WHEN 'central_ac' THEN '中央空调专项诊断' WHEN 'air_compressor' THEN '空压站专项体检' ELSE p.project_type_code END AS type, " +
                        "CASE p.measure_code WHEN 'control_strategy' THEN '控制策略' WHEN 'operation_check' THEN '运维排查' WHEN 'system_optimization' THEN '系统优化' ELSE p.measure_code END AS measure, " +
                        "CASE p.investment_level_code WHEN 'low' THEN '低' WHEN 'medium' THEN '中' WHEN 'high' THEN '高' ELSE p.investment_level_code END AS investment, " +
                        "CASE p.saving_potential_code WHEN 'low' THEN '低' WHEN 'medium' THEN '中' WHEN 'high' THEN '高' ELSE p.saving_potential_code END AS potential, " +
                        "p.estimated_saving, p.estimated_saving_unit, p.estimated_rate, p.payback_period, p.partner, " +
                        "CASE p.service_mode_code WHEN 'service' THEN '技术服务' WHEN 'emc' THEN 'EMC' WHEN 'hosting' THEN '托管' ELSE p.service_mode_code END AS mode, " +
                        "CASE p.priority_code WHEN 'high' THEN '高' WHEN 'medium' THEN '中' WHEN 'low' THEN '低' ELSE p.priority_code END AS priority, " +
                        "CASE p.status_code WHEN 'pending' THEN '待沟通' WHEN 'surveyed' THEN '已踏勘' WHEN 'approved' THEN '已立项' WHEN 'converted' THEN '已转化' ELSE p.status_code END AS status " +
                        "FROM project_suggestion p " +
                        "LEFT JOIN diagnosis_alert a ON a.id = p.source_alert_id " +
                        "LEFT JOIN building b ON b.id = p.building_id " +
                        "LEFT JOIN enterprise e ON e.id = p.enterprise_id " +
                        "WHERE p.deleted = 0 ORDER BY p.id"));
    }

    private List<Map<String, Object>> carbonFactors() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT id, CASE energy_type_code WHEN 'electricity' THEN '电' WHEN 'gas' THEN '天然气' WHEN 'water' THEN '水' ELSE energy_type_code END AS energy, " +
                        "factor_value AS factor, factor_unit AS unit, region_code AS region, " +
                        "CASE status_code WHEN 'enabled' THEN '启用' WHEN 'disabled' THEN '停用' ELSE status_code END AS status " +
                        "FROM carbon_factor WHERE deleted = 0 ORDER BY id"));
    }

    public List<Map<String, Object>> energyProfiles(String objectType) {
        String endDate = latestDataDate();
        String endDateTime = latestDataDateTime();
        List<Map<String, Object>> rows = camelizeRows(jdbcTemplate.queryForList(
                "SELECT p.id, p.profile_no, p.object_type, p.building_id, p.enterprise_id, COALESCE(b.name, e.name) AS object_name, " +
                        "COALESCE(b.name, e.name) AS name, c.name AS customer_name, " +
                        "CASE WHEN p.stat_start_date > '" + endDate + "' THEN '" + endDate + "' ELSE p.stat_start_date END AS stat_start_date, " +
                        "CASE WHEN p.stat_end_date > '" + endDate + "' THEN '" + endDate + "' ELSE p.stat_end_date END AS stat_end_date, p.score, p.grade_code AS grade, " +
                        "p.quality_grade_code, p.annual_electricity, p.annual_water, p.annual_gas, p.annual_carbon, p.night_ratio, p.weekend_ratio, " +
                        "p.conclusion, DATE_FORMAT(CASE WHEN p.generated_at > '" + endDateTime + "' THEN '" + endDateTime + "' ELSE p.generated_at END, '%Y-%m-%d') AS generated_at_text, " +
                        "CASE WHEN p.object_type = 'building' THEN " + dictLabel("building_type", "b.type_code") + " ELSE " + dictLabel("enterprise_industry", "e.industry_code") + " END AS object_type_code, " +
                        "COALESCE(b.area, e.area) AS area, b.floors, b.user_count AS users, b.open_time, " +
                        "CASE b.ac_type_code WHEN 'split' THEN '分体空调' WHEN 'vrf' THEN '多联机' WHEN 'central' THEN '中央空调' ELSE b.ac_type_code END AS ac_type, " +
                        "CASE b.lighting_type_code WHEN 'normal' THEN '普通照明' WHEN 'smart' THEN '智能照明' WHEN 'mixed' THEN '混合' ELSE b.lighting_type_code END AS lighting_type, " +
                        "e.product, e.output_value, e.output_amount, e.employee_count AS employees, e.energy_types, e.key_devices " +
                        "FROM energy_profile p " +
                        "LEFT JOIN building b ON b.id = p.building_id " +
                        "LEFT JOIN enterprise e ON e.id = p.enterprise_id " +
                        "LEFT JOIN customer c ON c.id = COALESCE(b.customer_id, e.customer_id) " +
                        "WHERE p.deleted = 0 AND p.object_type = ? AND (p.stat_start_date IS NULL OR p.stat_start_date <= '" + endDate + "') AND (p.generated_at IS NULL OR p.generated_at <= '" + endDateTime + "') ORDER BY p.generated_at DESC, p.id DESC",
                objectType));
        for (Map<String, Object> row : rows) {
            Object id = row.get("id");
            row.put("metrics", profileMetrics(id));
            row.put("conclusions", profileConclusions(id));
            row.put("alertCount", countByObject("diagnosis_alert", objectType, row));
            row.put("projectCount", countByObject("project_suggestion", objectType, row));
            row.put("energyStructure", profileEnergyStructure(row));
            row.put("alertDistribution", profileAlertDistribution(objectType, row));
            row.put("suggestions", profileSuggestions(objectType, row));
        }
        return rows;
    }

    private List<Map<String, Object>> importRecords() {
        String endDateTime = latestDataDateTime();
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT r.id, r.batch_no, r.file_name AS name, " +
                        "CASE r.import_type_code WHEN 'energy_data' THEN '能耗数据' WHEN 'device' THEN '设备台账' WHEN 'measure_point' THEN '测点配置' WHEN 'customer' THEN '客户档案' WHEN 'building' THEN '建筑档案' WHEN 'enterprise' THEN '企业档案' ELSE r.import_type_code END AS type, " +
                        "COALESCE(b.name, e.name, '全部对象') AS object_name, r.total_rows AS row_count, r.success_rows AS success, r.failed_rows AS failed, " +
                        "DATE_FORMAT(r.finished_at, '%Y-%m-%d %H:%i') AS time, " +
                        "CASE r.status_code WHEN 'success' THEN '导入成功' WHEN 'quality_pending' THEN '待质检' WHEN 'failed' THEN '导入失败' ELSE r.status_code END AS status " +
                        "FROM import_record r LEFT JOIN building b ON b.id = r.building_id LEFT JOIN enterprise e ON e.id = r.enterprise_id " +
                        "WHERE r.deleted = 0 AND (r.started_at IS NULL OR r.started_at <= '" + endDateTime + "') ORDER BY r.started_at DESC, r.id DESC"));
    }

    private List<Map<String, Object>> dataQualityChecks() {
        String endDateTime = latestDataDateTime();
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT q.id, q.check_no, r.batch_no, COALESCE(b.name, e.name, '全部对象') AS object_name, q.score, q.grade_code AS grade, " +
                        "CASE q.status_code WHEN 'completed' THEN '已完成' WHEN 'running' THEN '检查中' ELSE q.status_code END AS status, " +
                        "DATE_FORMAT(q.checked_at, '%Y-%m-%d %H:%i') AS checked_at_text " +
                        "FROM data_quality_check q LEFT JOIN import_record r ON r.id = q.import_record_id " +
                        "LEFT JOIN building b ON b.id = q.building_id LEFT JOIN enterprise e ON e.id = q.enterprise_id " +
                        "WHERE q.deleted = 0 AND (q.checked_at IS NULL OR q.checked_at <= '" + endDateTime + "') ORDER BY q.checked_at DESC, q.id DESC"));
    }

    private List<Map<String, Object>> dataQualityIssues() {
        String endDateTime = latestDataDateTime();
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT i.id, i.issue_code AS code, r.batch_no AS batch, COALESCE(b.name, e.name, '全部对象') AS object_name, mp.code AS point_code, " +
                        "CASE i.issue_type_code WHEN 'missing_value' THEN '缺失值' WHEN 'unit_mismatch' THEN '单位不一致' WHEN 'spike' THEN '异常突增' WHEN 'duplicate' THEN '重复值' WHEN 'negative_value' THEN '负值' WHEN 'point_not_found' THEN '测点不匹配' WHEN 'granularity_mixed' THEN '粒度混用' WHEN 'continuity_gap' THEN '时间不连续' ELSE i.issue_type_code END AS type, " +
                        "CASE i.severity_code WHEN 'serious' THEN '高' WHEN 'medium' THEN '中' WHEN 'normal' THEN '低' ELSE i.severity_code END AS level, " +
                        "DATE_FORMAT(i.data_time, '%Y-%m-%d %H:%i:%s') AS time, i.suggestion AS advice, " +
                        "CASE i.status_code WHEN 'pending' THEN '待处理' WHEN 'processed' THEN '已处理' WHEN 'ignored' THEN '已忽略' ELSE i.status_code END AS status " +
                        "FROM data_quality_issue i LEFT JOIN data_quality_check q ON q.id = i.quality_check_id " +
                        "LEFT JOIN import_record r ON r.id = q.import_record_id LEFT JOIN building b ON b.id = q.building_id LEFT JOIN enterprise e ON e.id = q.enterprise_id " +
                        "LEFT JOIN measure_point mp ON mp.id = i.measure_point_id WHERE i.deleted = 0 AND (i.data_time IS NULL OR i.data_time <= '" + endDateTime + "') ORDER BY i.id"));
    }

    private List<Map<String, Object>> users() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT u.id, u.username AS name, u.real_name, COALESCE(r.name, '未分配') AS role, u.phone, u.email, u.customer_id, COALESCE(c.name, '未绑定企业') AS company_name, " +
                        "CASE u.status_code WHEN 'enabled' THEN '启用' WHEN 'disabled' THEN '停用' ELSE u.status_code END AS status, " +
                        "DATE_FORMAT(u.last_login_at, '%Y-%m-%d %H:%i') AS last_login " +
                        "FROM sys_user u LEFT JOIN customer c ON c.id = u.customer_id AND c.deleted = 0 LEFT JOIN sys_user_role ur ON ur.user_id = u.id AND ur.deleted = 0 " +
                        "LEFT JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 WHERE u.deleted = 0 ORDER BY u.id"));
    }

    private List<Map<String, Object>> roles() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT r.id, r.name, COUNT(DISTINCT ur.user_id) AS users, COUNT(DISTINCT rm.menu_id) AS menu_count, " +
                        "CASE r.status_code WHEN 'enabled' THEN '启用' WHEN 'disabled' THEN '停用' ELSE r.status_code END AS status " +
                        "FROM sys_role r LEFT JOIN sys_user_role ur ON ur.role_id = r.id AND ur.deleted = 0 " +
                        "LEFT JOIN sys_role_menu rm ON rm.role_id = r.id AND rm.deleted = 0 WHERE r.deleted = 0 GROUP BY r.id ORDER BY r.id"));
    }

    private List<Map<String, Object>> dictionaries() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT t.id, t.code, t.name, GROUP_CONCAT(i.name ORDER BY i.sort_order SEPARATOR '、') AS values_text, COUNT(i.id) AS item_count, " +
                        "CASE t.status_code WHEN 'enabled' THEN '启用' WHEN 'disabled' THEN '停用' ELSE t.status_code END AS status " +
                        "FROM dict_type t LEFT JOIN dict_item i ON i.dict_type_id = t.id AND i.deleted = 0 " +
                        "WHERE t.deleted = 0 GROUP BY t.id ORDER BY t.id"));
    }

    private Map<String, Object> metric(String label, Object value, String unit, String trend) {
        Map<String, Object> metric = new LinkedHashMap<>();
        metric.put("label", label);
        metric.put("value", value);
        metric.put("unit", unit);
        metric.put("trend", trend);
        return metric;
    }

    private Map<String, Object> summary(List<Map<String, Object>> metrics, List<Map<String, Object>> distributionItems) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("metrics", metrics);
        result.put("distributionItems", distributionItems);
        return result;
    }

    public Map<String, Object> dataQualitySummary() {
        long checkCount = count("data_quality_check");
        long issueCount = count("data_quality_issue");
        long pendingCount = countWhere("data_quality_issue", "status_code = 'pending'");
        Object avgScore = scalar("SELECT COALESCE(ROUND(AVG(score)),0) FROM data_quality_check WHERE deleted = 0");
        List<Map<String, Object>> scoreItems = new ArrayList<>();
        scoreItems.add(scoreItem("完整性", qualityDimensionScore("missing_value")));
        scoreItems.add(scoreItem("准确性", qualityDimensionScore("negative_value", "spike")));
        scoreItems.add(scoreItem("一致性", qualityDimensionScore("unit_mismatch")));
        scoreItems.add(scoreItem("时效性", qualityDimensionScore("continuity_gap")));
        scoreItems.add(scoreItem("有效性", qualityDimensionScore("duplicate", "point_not_found")));

        Map<String, Object> result = summary(
                Arrays.asList(
                        metric("检查批次数", checkCount, "次", "实时统计"),
                        metric("异常记录数", issueCount, "条", "实时统计"),
                        metric("平均质量评分", avgScore, "分", "实时统计"),
                        metric("待处理问题数", pendingCount, "个", "实时统计")),
                grouped("SELECT CASE severity_code WHEN 'serious' THEN '高' WHEN 'medium' THEN '中' WHEN 'normal' THEN '低' ELSE severity_code END AS name, COUNT(*) AS value FROM data_quality_issue WHERE deleted = 0 GROUP BY severity_code ORDER BY value DESC"));
        result.put("scoreItems", scoreItems);
        return result;
    }

    private Map<String, Object> scoreItem(String name, int value) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", name);
        item.put("value", value);
        return item;
    }

    private int qualityDimensionScore(String... issueTypes) {
        if (issueTypes.length == 0) {
            return 100;
        }
        String quoted = Arrays.stream(issueTypes).map(type -> "'" + type + "'").collect(Collectors.joining(","));
        long issueCount = countSql("SELECT COUNT(*) FROM data_quality_issue WHERE deleted = 0 AND issue_type_code IN (" + quoted + ")");
        return Math.max(60, 100 - (int) issueCount * 3);
    }

    private List<Map<String, Object>> grouped(String sql) {
        return camelizeRows(jdbcTemplate.queryForList(sql));
    }

    private List<Map<String, Object>> energyRank(String objectType) {
        String idColumn = "building".equals(objectType) ? "building_id" : "enterprise_id";
        String joinTable = "building".equals(objectType) ? "building" : "enterprise";
        String alias = "building".equals(objectType) ? "b" : "e";
        String endMonth = latestDataMonth();
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT " + alias + ".name AS name, COALESCE(SUM(s.electricity),0) AS value " +
                        "FROM energy_monthly_stat s JOIN " + joinTable + " " + alias + " ON " + alias + ".id = s." + idColumn + " " +
                        "WHERE s.deleted = 0 AND " + alias + ".deleted = 0 AND s.object_type = ? AND s.stat_month BETWEEN ? AND ? " +
                        "GROUP BY " + alias + ".id, " + alias + ".name ORDER BY value DESC LIMIT 10",
                objectType,
                DISPLAY_START_MONTH,
                endMonth));
    }

    private long countWhere(String table, String where) {
        return countSql("SELECT COUNT(*) FROM " + table + " WHERE deleted = 0 AND " + where);
    }

    private long countSql(String sql) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class);
        return value == null ? 0L : value;
    }

    private long countUnassignedRoles() {
        Long value = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role r WHERE r.deleted = 0 AND NOT EXISTS (SELECT 1 FROM sys_user_role ur WHERE ur.role_id = r.id AND ur.deleted = 0)",
                Long.class);
        return value == null ? 0L : value;
    }

    private String sum(String table, String column) {
        BigDecimal value = jdbcTemplate.queryForObject("SELECT COALESCE(SUM(" + column + "),0) FROM " + table + " WHERE deleted = 0", BigDecimal.class);
        return value == null ? "0" : String.format("%,.0f", value.doubleValue());
    }

    private Object scalar(String sql) {
        Object value = jdbcTemplate.queryForObject(sql, Object.class);
        if (value instanceof BigDecimal) {
            BigDecimal decimal = (BigDecimal) value;
            return decimal.stripTrailingZeros().toPlainString();
        }
        return value == null ? 0 : value;
    }

    private long countGrade(String objectType, String... grades) {
        String quoted = Arrays.stream(grades).map(grade -> "'" + grade + "'").collect(Collectors.joining(","));
        return countSql("SELECT COUNT(*) FROM energy_profile WHERE deleted = 0 AND object_type = '" + objectType + "' AND grade_code IN (" + quoted + ")");
    }

    private String latestMonthTotal(String column) {
        String endMonth = latestDataMonth();
        BigDecimal value = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(" + column + "), 0) FROM energy_monthly_stat " +
                        "WHERE deleted = 0 AND stat_month = (SELECT MAX(stat_month) FROM energy_monthly_stat WHERE deleted = 0 AND stat_month <= ?)",
                BigDecimal.class,
                endMonth);
        if (value == null) {
            return "0";
        }
        return String.format("%,.0f", value.doubleValue());
    }

    private String latestDashboardUpdateTime() {
        String value = jdbcTemplate.queryForObject(
                "SELECT DATE_FORMAT(MAX(data_time), '%Y-%m-%d %H:%i') FROM energy_data WHERE deleted = 0",
                String.class);
        if (StringUtils.hasText(value)) {
            return value;
        }
        return latestDataDate();
    }

    private String latestDataDate() {
        String value = jdbcTemplate.queryForObject(
                "SELECT COALESCE(DATE_FORMAT(MAX(latest_date), '%Y-%m-%d'), ?) FROM (" +
                        "SELECT DATE(MAX(data_time)) AS latest_date FROM energy_data WHERE deleted = 0 " +
                        "UNION ALL SELECT MAX(stat_date) AS latest_date FROM energy_daily_stat WHERE deleted = 0" +
                        ") t",
                String.class,
                DISPLAY_END_DATE);
        return StringUtils.hasText(value) ? value : DISPLAY_END_DATE;
    }

    private String latestDataDateTime() {
        return latestDataDate() + " 23:59:59";
    }

    private String latestDataMonth() {
        return latestDataDate().substring(0, 7);
    }

    private String dictLabel(String dictTypeCode, String valueColumn) {
        return "COALESCE((SELECT di.name FROM dict_item di JOIN dict_type dt ON dt.id = di.dict_type_id " +
                "WHERE dt.code = '" + dictTypeCode + "' AND di.code = " + valueColumn + " AND di.deleted = 0 AND dt.deleted = 0 LIMIT 1), " + valueColumn + ")";
    }

    private String dictGroupedSql(String table, String dictTypeCode, String valueColumn) {
        return "SELECT COALESCE(" + dictLabel(dictTypeCode, "g.code") + ", '未填写') AS name, g.value " +
                "FROM (SELECT " + valueColumn + " AS code, COUNT(*) AS value FROM " + table + " WHERE deleted = 0 GROUP BY " + valueColumn + ") g " +
                "ORDER BY g.value DESC";
    }

    private List<Map<String, Object>> profileMetrics(Object profileId) {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT metric_code, metric_name, metric_value, unit, benchmark_value, status_code, sort_order " +
                        "FROM energy_profile_metric WHERE profile_id = ? AND deleted = 0 ORDER BY sort_order",
                profileId));
    }

    private List<Map<String, Object>> profileConclusions(Object profileId) {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT conclusion_type_code, content, severity_code, sort_order " +
                        "FROM energy_profile_conclusion WHERE profile_id = ? AND deleted = 0 ORDER BY sort_order",
                profileId));
    }

    private List<Map<String, Object>> reportSections(Object reportId) {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT section_code, title, content, sort_order FROM report_section WHERE report_id = ? AND deleted = 0 ORDER BY sort_order",
                reportId));
    }

    private List<Map<String, Object>> profileEnergyStructure(Map<String, Object> row) {
        BigDecimal electricity = decimalValue(row.get("annualElectricity")).divide(new BigDecimal("1229"), 4, java.math.RoundingMode.HALF_UP);
        BigDecimal water = decimalValue(row.get("annualWater")).multiply(new BigDecimal("0.0000857"));
        BigDecimal gas = decimalValue(row.get("annualGas")).multiply(new BigDecimal("0.00133"));
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(nameValue("电力折标", electricity));
        rows.add(nameValue("用水折标", water));
        rows.add(nameValue("天然气折标", gas));
        return rows;
    }

    private List<Map<String, Object>> profileAlertDistribution(String objectType, Map<String, Object> row) {
        Object objectId = "building".equals(objectType) ? row.get("buildingId") : row.get("enterpriseId");
        if (objectId == null) return List.of();
        String idColumn = "building".equals(objectType) ? "building_id" : "enterprise_id";
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT CASE alert_type_code WHEN 'electricity' THEN '用电异常' WHEN 'water' THEN '用水异常' WHEN 'building' THEN '建筑异常' WHEN 'enterprise' THEN '企业异常' ELSE alert_type_code END AS name, COUNT(*) AS value " +
                        "FROM diagnosis_alert WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? GROUP BY alert_type_code ORDER BY value DESC",
                objectType,
                objectId));
    }

    private List<Map<String, Object>> profileSuggestions(String objectType, Map<String, Object> row) {
        Object objectId = "building".equals(objectType) ? row.get("buildingId") : row.get("enterpriseId");
        if (objectId == null) return List.of();
        String idColumn = "building".equals(objectType) ? "building_id" : "enterprise_id";
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT name, " +
                        "CASE project_type_code WHEN 'ac_optimization' THEN '空调运行优化' WHEN 'water_leakage' THEN '水管网漏损治理' WHEN 'central_ac' THEN '中央空调专项诊断' WHEN 'air_compressor' THEN '空压站专项体检' ELSE project_type_code END AS type, " +
                        "estimated_saving, estimated_saving_unit, estimated_rate, payback_period, priority_code, status_code " +
                        "FROM project_suggestion WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? ORDER BY priority_code DESC, id DESC LIMIT 6",
                objectType,
                objectId));
    }

    private Map<String, Object> nameValue(String name, BigDecimal value) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", name);
        item.put("value", value.setScale(2, java.math.RoundingMode.HALF_UP));
        return item;
    }

    private BigDecimal decimalValue(Object value) {
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return BigDecimal.valueOf(((Number) value).doubleValue());
        return BigDecimal.ZERO;
    }

    private long countByObject(String table, String objectType, Map<String, Object> row) {
        Object objectId = "building".equals(objectType) ? row.get("buildingId") : row.get("enterpriseId");
        if (objectId == null) {
            return 0L;
        }
        String idColumn = "building".equals(objectType) ? "building_id" : "enterprise_id";
        Long value = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE object_type = ? AND " + idColumn + " = ? AND deleted = 0",
                Long.class,
                objectType,
                objectId);
        return value == null ? 0L : value;
    }

    private List<Map<String, Object>> camelizeRows(List<Map<String, Object>> rows) {
        return rows.stream().map(this::camelize).collect(Collectors.toList());
    }

    private Map<String, Object> camelize(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        row.forEach((key, value) -> {
            if (isInternalColumn(key)) {
                return;
            }
            if ("created_at_text".equals(key)) {
                result.put("createdAt", value);
            } else if ("checked_at_text".equals(key)) {
                result.put("checkedAt", value);
            } else if ("generated_at_text".equals(key)) {
                result.put("generatedAt", value);
            } else if ("values_text".equals(key)) {
                result.put("values", value);
            } else if ("row_count".equals(key)) {
                result.put("rows", value);
            } else if ("energy_types".equals(key) && value instanceof String) {
                result.put("energyTypes", Arrays.asList(((String) value).split("、")));
            } else {
                result.put(toCamel(key), value);
            }
        });
        return result;
    }

    private boolean isInternalColumn(String key) {
        return "created_by".equals(key) || "updated_by".equals(key) || "updated_at".equals(key) || "deleted".equals(key);
    }

    private Map<String, Object> filter(String table, Map<String, Object> body, List<String> allowedFields) {
        Map<String, Object> normalized = normalizeInput(table, body);
        Map<String, Object> result = new LinkedHashMap<>();
        for (String field : allowedFields) {
            if (normalized.containsKey(field) && columnName(table, field) != null) {
                Object value = normalized.get(field);
                if ("energyTypes".equals(field) && value instanceof List) {
                    result.put(field, ((List<?>) value).stream().map(String::valueOf).collect(Collectors.joining("、")));
                } else {
                    result.put(field, value);
                }
            }
        }
        return result;
    }

    private Map<String, Object> normalizeInput(String table, Map<String, Object> body) {
        Map<String, Object> result = new LinkedHashMap<>(body);
        if ("device".equals(table) && body.containsKey("objectType") && body.containsKey("objectId")) {
            if ("building".equals(body.get("objectType"))) {
                result.put("buildingId", body.get("objectId"));
            } else if ("enterprise".equals(body.get("objectType"))) {
                result.put("enterpriseId", body.get("objectId"));
            }
        }
        if ("check_task".equals(table) && body.containsKey("objectType") && body.containsKey("objectName")) {
            String objectType = String.valueOf(body.get("objectType"));
            Long id = resolveObjectId(objectType, String.valueOf(body.get("objectName")));
            if (id != null) {
                result.put("building".equals(objectType) ? "buildingId" : "enterpriseId", id);
            }
        }
        if (body.containsKey("status")) {
            result.put("status", normalizeStatus(table, String.valueOf(body.get("status"))));
        }
        if (body.containsKey("grade")) {
            result.put("grade", body.get("grade"));
        }
        return result;
    }

    private Long resolveObjectId(String objectType, String objectName) {
        String table = "building".equals(objectType) ? "building" : "enterprise";
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM " + table + " WHERE name = ? AND deleted = 0 LIMIT 1", Long.class, objectName);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private String normalizeStatus(String table, String status) {
        if ("check_task".equals(table)) {
            if ("未开始".equals(status)) return "not_started";
            if ("运行中".equals(status)) return "running";
            if ("已完成".equals(status)) return "completed";
            if ("已生成报告".equals(status)) return "reported";
        }
        if ("diagnosis_alert".equals(table)) {
            if ("未处理".equals(status)) return "pending";
            if ("已确认".equals(status)) return "confirmed";
            if ("已忽略".equals(status)) return "ignored";
        }
        if ("report_record".equals(table)) {
            if ("可下载".equals(status)) return "ready";
            if ("待复核".equals(status)) return "reviewing";
            if ("草稿".equals(status)) return "draft";
        }
        if ("project_suggestion".equals(table)) {
            if ("待沟通".equals(status)) return "pending";
            if ("已踏勘".equals(status)) return "surveyed";
            if ("已立项".equals(status)) return "approved";
            if ("已转化".equals(status)) return "converted";
        }
        if ("carbon_factor".equals(table)) {
            if ("启用".equals(status)) return "enabled";
            if ("停用".equals(status)) return "disabled";
        }
        return status;
    }

    private String toCamel(String input) {
        StringBuilder builder = new StringBuilder();
        boolean upperNext = false;
        for (char c : input.toCharArray()) {
            if (c == '_') {
                upperNext = true;
            } else if (upperNext) {
                builder.append(Character.toUpperCase(c));
                upperNext = false;
            } else {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    private String toSnake(String input) {
        if (!StringUtils.hasText(input)) {
            return input;
        }
        StringBuilder builder = new StringBuilder();
        for (char c : input.toCharArray()) {
            if (Character.isUpperCase(c)) {
                builder.append('_').append(Character.toLowerCase(c));
            } else {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    private String columnName(String table, String input) {
        if ("customer".equals(table)) {
            if ("type".equals(input)) return "type_code";
            if ("region".equals(input)) return "region_city";
            if ("contact".equals(input)) return "contact_name";
            if ("phone".equals(input)) return "contact_phone";
            if ("stage".equals(input)) return "service_stage_code";
            if ("mode".equals(input)) return "cooperation_mode_code";
        }
        if ("building".equals(table)) {
            if ("type".equals(input)) return "type_code";
            if ("users".equals(input)) return "user_count";
            if ("openTime".equals(input)) return "open_time";
            if ("acType".equals(input)) return "ac_type_code";
            if ("lightingType".equals(input)) return "lighting_type_code";
            if ("metering".equals(input)) return "has_sub_metering";
            if ("waterMeter".equals(input)) return "has_water_meter";
            if ("score".equals(input) || "grade".equals(input)) return null;
        }
        if ("enterprise".equals(table)) {
            if ("industry".equals(input)) return "industry_code";
            if ("employees".equals(input)) return "employee_count";
            if ("score".equals(input) || "grade".equals(input)) return null;
        }
        if ("device".equals(table)) {
            if ("type".equals(input)) return "type_code";
            if ("communication".equals(input)) return "communication_code";
            if ("status".equals(input)) return "online_status_code";
            if ("objectId".equals(input)) return null;
        }
        if ("measure_point".equals(table)) {
            if ("dataType".equals(input)) return "data_type_code";
            if ("energyType".equals(input)) return "energy_type_code";
            if ("analysis".equals(input)) return "is_analysis_enabled";
            if ("check".equals(input)) return "is_check_enabled";
        }
        if ("diagnosis_rule".equals(table)) {
            if ("category".equals(input)) return "category_code";
            if ("logic".equals(input)) return "logic_text";
            if ("threshold".equals(input)) return null;
        }
        if ("check_task".equals(table)) {
            if ("objectName".equals(input)) return null;
            if ("status".equals(input)) return "status_code";
            if ("grade".equals(input)) return "grade_code";
            if ("qualityGrade".equals(input)) return null;
        }
        if ("diagnosis_alert".equals(table)) {
            if ("code".equals(input)) return "alert_no";
            if ("taskName".equals(input) || "ruleCode".equals(input) || "objectName".equals(input) || "time".equals(input) || "level".equals(input)) return null;
            if ("type".equals(input)) return "alert_type_code";
            if ("status".equals(input)) return "status_code";
        }
        if ("report_record".equals(table)) {
            if ("type".equals(input)) return "type_code";
            if ("objectName".equals(input) || "taskName".equals(input) || "engineer".equals(input)) return null;
            if ("createdAt".equals(input)) return "generated_at";
            if ("status".equals(input)) return "status_code";
        }
        if ("project_suggestion".equals(table)) {
            if ("sourceAlert".equals(input) || "objectName".equals(input)) return null;
            if ("type".equals(input)) return "project_type_code";
            if ("measure".equals(input)) return "measure_code";
            if ("investment".equals(input)) return "investment_level_code";
            if ("potential".equals(input)) return "saving_potential_code";
            if ("mode".equals(input)) return "service_mode_code";
            if ("priority".equals(input)) return "priority_code";
            if ("status".equals(input)) return "status_code";
        }
        if ("carbon_factor".equals(table)) {
            if ("energy".equals(input)) return "energy_type_code";
            if ("factor".equals(input)) return "factor_value";
            if ("unit".equals(input)) return "factor_unit";
            if ("region".equals(input)) return "region_code";
            if ("status".equals(input)) return "status_code";
        }
        String snake = toSnake(input);
        return snake == null ? null : snake.toLowerCase(Locale.ROOT);
    }
}
