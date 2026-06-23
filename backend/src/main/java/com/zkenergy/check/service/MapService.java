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
import java.util.stream.Collectors;

@Service
public class MapService {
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
        result.put("token", "demo-token-" + row.get("username"));
        return result;
    }

    public List<Map<String, Object>> monthlyEnergy() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT CONCAT(CAST(SUBSTRING(stat_month, 6, 2) AS UNSIGNED), '月') AS month, " +
                        "SUM(electricity) AS electricity, SUM(water) AS water, SUM(gas) AS gas, SUM(carbon) AS carbon " +
                        "FROM energy_monthly_stat WHERE deleted = 0 GROUP BY stat_month ORDER BY stat_month");
        return camelizeRows(rows);
    }

    public List<Map<String, Object>> hourlyEnergy() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT DATE_FORMAT(data_time, '%Y-%m-%d %H:%i') AS time, " +
                        "SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value ELSE 0 END) AS electricity, " +
                        "SUM(CASE WHEN energy_type_code = 'water' THEN data_value ELSE 0 END) AS water " +
                        "FROM energy_data WHERE granularity_code = 'hour' AND deleted = 0 " +
                        "GROUP BY data_time ORDER BY data_time");
        return camelizeRows(rows);
    }

    public Map<String, Object> dashboard() {
        List<Map<String, Object>> monthly = monthlyEnergy();
        List<Map<String, Object>> alerts = list("diagnosis_alert", "id DESC");
        Map<String, Object> result = new LinkedHashMap<>();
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
        return result;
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
                        java.sql.Timestamp.valueOf("2026-06-17 00:00:00"),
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
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT b.id, b.customer_id, b.name, " + dictLabel("building_type", "b.type_code") + " AS type, b.area, b.floors, b.user_count AS users, b.open_time, " +
                        "CASE b.ac_type_code WHEN 'split' THEN '分体空调' WHEN 'vrf' THEN '多联机' WHEN 'central' THEN '中央空调' ELSE b.ac_type_code END AS ac_type, " +
                        "CASE b.lighting_type_code WHEN 'normal' THEN '普通照明' WHEN 'smart' THEN '智能照明' WHEN 'mixed' THEN '混合' ELSE b.lighting_type_code END AS lighting_type, " +
                        "b.has_sub_metering AS metering, b.has_water_meter AS water_meter, " +
                        "COALESCE(p.score, 75) AS score, COALESCE(p.grade_code, 'B') AS grade " +
                        "FROM building b LEFT JOIN energy_profile p ON p.id = (" +
                        "SELECT p2.id FROM energy_profile p2 WHERE p2.object_type = 'building' AND p2.building_id = b.id AND p2.deleted = 0 ORDER BY p2.generated_at DESC, p2.id DESC LIMIT 1" +
                        ") WHERE b.deleted = 0 ORDER BY b.id"));
    }

    private List<Map<String, Object>> enterprises() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT e.id, e.customer_id, e.name, " + dictLabel("enterprise_industry", "e.industry_code") + " AS industry, e.product, e.output_value, e.output_amount, e.area, " +
                        "e.employee_count AS employees, e.energy_types, e.key_devices, COALESCE(p.score, 75) AS score, COALESCE(p.grade_code, 'B') AS grade " +
                        "FROM enterprise e LEFT JOIN energy_profile p ON p.id = (" +
                        "SELECT p2.id FROM energy_profile p2 WHERE p2.object_type = 'enterprise' AND p2.enterprise_id = e.id AND p2.deleted = 0 ORDER BY p2.generated_at DESC, p2.id DESC LIMIT 1" +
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
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT t.id, t.task_no, t.name, t.object_type, t.building_id, t.enterprise_id, " +
                        "COALESCE(b.name, e.name) AS object_name, t.start_date, t.end_date, " +
                        "COALESCE(r.quality_grade_code, q.grade_code, 'B') AS quality_grade, t.score, t.grade_code AS grade, " +
                        "CASE t.status_code WHEN 'not_started' THEN '未开始' WHEN 'running' THEN '运行中' WHEN 'completed' THEN '已完成' WHEN 'reported' THEN '已生成报告' ELSE t.status_code END AS status " +
                        "FROM check_task t " +
                        "LEFT JOIN building b ON b.id = t.building_id " +
                        "LEFT JOIN enterprise e ON e.id = t.enterprise_id " +
                        "LEFT JOIN data_quality_check q ON q.id = t.quality_check_id " +
                        "LEFT JOIN check_result r ON r.check_task_id = t.id AND r.deleted = 0 " +
                        "WHERE t.deleted = 0 ORDER BY t.id"));
    }

    private List<Map<String, Object>> alerts() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT a.id, a.alert_no AS code, t.name AS task_name, " +
                        "CASE a.alert_type_code WHEN 'electricity' THEN '用电' WHEN 'water' THEN '用水' WHEN 'building' THEN '建筑' WHEN 'enterprise' THEN '企业' ELSE a.alert_type_code END AS type, " +
                        "r.code AS rule_code, COALESCE(b.name, e.name) AS object_name, DATE_FORMAT(a.occurred_at, '%Y-%m-%d') AS time, " +
                        "CASE a.severity_code WHEN 'serious' THEN '严重' WHEN 'medium' THEN '中等' WHEN 'normal' THEN '一般' ELSE a.severity_code END AS level, " +
                        "a.basis, a.suggestion, CASE a.status_code WHEN 'pending' THEN '未处理' WHEN 'confirmed' THEN '已确认' WHEN 'ignored' THEN '已忽略' ELSE a.status_code END AS status " +
                        "FROM diagnosis_alert a " +
                        "LEFT JOIN check_task t ON t.id = a.check_task_id " +
                        "LEFT JOIN diagnosis_rule r ON r.id = a.rule_id " +
                        "LEFT JOIN building b ON b.id = a.building_id " +
                        "LEFT JOIN enterprise e ON e.id = a.enterprise_id " +
                        "WHERE a.deleted = 0 ORDER BY a.id"));
    }

    private List<Map<String, Object>> reports() {
        List<Map<String, Object>> rows = camelizeRows(jdbcTemplate.queryForList(
                "SELECT r.id, r.report_no, r.name, " +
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
                "SELECT p.id, p.name, COALESCE(a.basis, '') AS source_alert, COALESCE(b.name, e.name) AS object_name, " +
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
        List<Map<String, Object>> rows = camelizeRows(jdbcTemplate.queryForList(
                "SELECT p.id, p.profile_no, p.object_type, p.building_id, p.enterprise_id, COALESCE(b.name, e.name) AS object_name, " +
                        "COALESCE(b.name, e.name) AS name, c.name AS customer_name, p.stat_start_date, p.stat_end_date, p.score, p.grade_code AS grade, " +
                        "p.quality_grade_code, p.annual_electricity, p.annual_water, p.annual_gas, p.annual_carbon, p.night_ratio, p.weekend_ratio, " +
                        "p.conclusion, DATE_FORMAT(p.generated_at, '%Y-%m-%d') AS generated_at_text, " +
                        "CASE WHEN p.object_type = 'building' THEN " + dictLabel("building_type", "b.type_code") + " ELSE " + dictLabel("enterprise_industry", "e.industry_code") + " END AS object_type_code, " +
                        "COALESCE(b.area, e.area) AS area, b.floors, b.user_count AS users, b.open_time, " +
                        "CASE b.ac_type_code WHEN 'split' THEN '分体空调' WHEN 'vrf' THEN '多联机' WHEN 'central' THEN '中央空调' ELSE b.ac_type_code END AS ac_type, " +
                        "CASE b.lighting_type_code WHEN 'normal' THEN '普通照明' WHEN 'smart' THEN '智能照明' WHEN 'mixed' THEN '混合' ELSE b.lighting_type_code END AS lighting_type, " +
                        "e.product, e.output_value, e.output_amount, e.employee_count AS employees, e.energy_types, e.key_devices " +
                        "FROM energy_profile p " +
                        "LEFT JOIN building b ON b.id = p.building_id " +
                        "LEFT JOIN enterprise e ON e.id = p.enterprise_id " +
                        "LEFT JOIN customer c ON c.id = COALESCE(b.customer_id, e.customer_id) " +
                        "WHERE p.deleted = 0 AND p.object_type = ? ORDER BY p.generated_at DESC, p.id DESC",
                objectType));
        for (Map<String, Object> row : rows) {
            Object id = row.get("id");
            row.put("metrics", profileMetrics(id));
            row.put("conclusions", profileConclusions(id));
            row.put("alertCount", countByObject("diagnosis_alert", objectType, row));
            row.put("projectCount", countByObject("project_suggestion", objectType, row));
        }
        return rows;
    }

    private List<Map<String, Object>> importRecords() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT r.id, r.batch_no, r.file_name AS name, " +
                        "CASE r.import_type_code WHEN 'energy_data' THEN '能耗数据' WHEN 'device' THEN '设备台账' WHEN 'measure_point' THEN '测点配置' WHEN 'customer' THEN '客户档案' WHEN 'building' THEN '建筑档案' WHEN 'enterprise' THEN '企业档案' ELSE r.import_type_code END AS type, " +
                        "COALESCE(b.name, e.name, '全部对象') AS object_name, r.total_rows AS row_count, r.success_rows AS success, r.failed_rows AS failed, " +
                        "DATE_FORMAT(r.finished_at, '%Y-%m-%d %H:%i') AS time, " +
                        "CASE r.status_code WHEN 'success' THEN '导入成功' WHEN 'quality_pending' THEN '待质检' WHEN 'failed' THEN '导入失败' ELSE r.status_code END AS status " +
                        "FROM import_record r LEFT JOIN building b ON b.id = r.building_id LEFT JOIN enterprise e ON e.id = r.enterprise_id " +
                        "WHERE r.deleted = 0 ORDER BY r.started_at DESC, r.id DESC"));
    }

    private List<Map<String, Object>> dataQualityChecks() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT q.id, q.check_no, r.batch_no, COALESCE(b.name, e.name, '全部对象') AS object_name, q.score, q.grade_code AS grade, " +
                        "CASE q.status_code WHEN 'completed' THEN '已完成' WHEN 'running' THEN '检查中' ELSE q.status_code END AS status, " +
                        "DATE_FORMAT(q.checked_at, '%Y-%m-%d %H:%i') AS checked_at_text " +
                        "FROM data_quality_check q LEFT JOIN import_record r ON r.id = q.import_record_id " +
                        "LEFT JOIN building b ON b.id = q.building_id LEFT JOIN enterprise e ON e.id = q.enterprise_id " +
                        "WHERE q.deleted = 0 ORDER BY q.checked_at DESC, q.id DESC"));
    }

    private List<Map<String, Object>> dataQualityIssues() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT i.id, i.issue_code AS code, r.batch_no AS batch, COALESCE(b.name, e.name, '全部对象') AS object_name, mp.code AS point_code, " +
                        "CASE i.issue_type_code WHEN 'missing_value' THEN '缺失值' WHEN 'unit_mismatch' THEN '单位不一致' WHEN 'spike' THEN '异常突增' WHEN 'duplicate' THEN '重复值' WHEN 'negative_value' THEN '负值' WHEN 'point_not_found' THEN '测点不匹配' WHEN 'granularity_mixed' THEN '粒度混用' WHEN 'continuity_gap' THEN '时间不连续' ELSE i.issue_type_code END AS type, " +
                        "CASE i.severity_code WHEN 'serious' THEN '高' WHEN 'medium' THEN '中' WHEN 'normal' THEN '低' ELSE i.severity_code END AS level, " +
                        "DATE_FORMAT(i.data_time, '%Y-%m-%d %H:%i:%s') AS time, i.suggestion AS advice, " +
                        "CASE i.status_code WHEN 'pending' THEN '待处理' WHEN 'processed' THEN '已处理' WHEN 'ignored' THEN '已忽略' ELSE i.status_code END AS status " +
                        "FROM data_quality_issue i LEFT JOIN data_quality_check q ON q.id = i.quality_check_id " +
                        "LEFT JOIN import_record r ON r.id = q.import_record_id LEFT JOIN building b ON b.id = q.building_id LEFT JOIN enterprise e ON e.id = q.enterprise_id " +
                        "LEFT JOIN measure_point mp ON mp.id = i.measure_point_id WHERE i.deleted = 0 ORDER BY i.id"));
    }

    private List<Map<String, Object>> users() {
        return camelizeRows(jdbcTemplate.queryForList(
                "SELECT u.id, u.username AS name, u.real_name, COALESCE(r.name, '未分配') AS role, u.phone, u.email, " +
                        "CASE u.status_code WHEN 'enabled' THEN '启用' WHEN 'disabled' THEN '停用' ELSE u.status_code END AS status, " +
                        "DATE_FORMAT(u.last_login_at, '%Y-%m-%d %H:%i') AS last_login " +
                        "FROM sys_user u LEFT JOIN sys_user_role ur ON ur.user_id = u.id AND ur.deleted = 0 " +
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

    private String latestMonthTotal(String column) {
        BigDecimal value = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(" + column + "), 0) FROM energy_monthly_stat " +
                        "WHERE deleted = 0 AND stat_month = (SELECT MAX(stat_month) FROM energy_monthly_stat WHERE deleted = 0)",
                BigDecimal.class);
        if (value == null) {
            return "0";
        }
        return String.format("%,.0f", value.doubleValue());
    }

    private String dictLabel(String dictTypeCode, String valueColumn) {
        return "COALESCE((SELECT di.name FROM dict_item di JOIN dict_type dt ON dt.id = di.dict_type_id " +
                "WHERE dt.code = '" + dictTypeCode + "' AND di.code = " + valueColumn + " AND di.deleted = 0 AND dt.deleted = 0 LIMIT 1), " + valueColumn + ")";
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
        if (result.containsKey("objectType")) {
            result.put("objectType", normalizeObjectType(String.valueOf(result.get("objectType"))));
        }
        if ("customer".equals(table)) {
            result.putIfAbsent("type", "enterprise");
            result.putIfAbsent("stage", "checking");
            result.putIfAbsent("mode", "check");
        }
        if ("building".equals(table)) {
            result.putIfAbsent("customerId", firstId("customer"));
            result.putIfAbsent("type", "office");
        }
        if ("enterprise".equals(table)) {
            result.putIfAbsent("customerId", firstId("customer"));
            result.putIfAbsent("industry", "other");
        }
        if ("device".equals(table)) {
            result.putIfAbsent("code", generatedNo("DEV"));
            result.putIfAbsent("type", "electric_meter");
            result.putIfAbsent("objectType", "building");
            result.putIfAbsent("communication", "api");
            result.putIfAbsent("status", "online");
            if ("building".equals(result.get("objectType")) && !result.containsKey("buildingId")) {
                result.put("buildingId", firstId("building"));
            } else if ("enterprise".equals(result.get("objectType")) && !result.containsKey("enterpriseId")) {
                result.put("enterpriseId", firstId("enterprise"));
            }
        }
        if ("device".equals(table) && body.containsKey("objectType") && body.containsKey("objectId")) {
            if ("building".equals(result.get("objectType"))) {
                result.put("buildingId", body.get("objectId"));
                result.remove("enterpriseId");
            } else if ("enterprise".equals(result.get("objectType"))) {
                result.put("enterpriseId", body.get("objectId"));
                result.remove("buildingId");
            }
        }
        if ("measure_point".equals(table)) {
            result.putIfAbsent("code", generatedNo("MP"));
            result.putIfAbsent("deviceId", firstId("device"));
            result.putIfAbsent("dataType", "numeric");
            result.putIfAbsent("energyType", "electricity");
            result.putIfAbsent("unit", "kWh");
            result.putIfAbsent("analysis", 1);
            result.putIfAbsent("check", 1);
        }
        if ("diagnosis_rule".equals(table)) {
            result.putIfAbsent("code", generatedNo("RULE"));
            result.putIfAbsent("category", "electricity");
            result.putIfAbsent("enabled", 1);
        }
        if ("check_task".equals(table)) {
            result.putIfAbsent("taskNo", generatedNo("TASK"));
            result.putIfAbsent("objectType", "building");
            if ("building".equals(result.get("objectType")) && !result.containsKey("buildingId")) {
                result.put("buildingId", firstId("building"));
            } else if ("enterprise".equals(result.get("objectType")) && !result.containsKey("enterpriseId")) {
                result.put("enterpriseId", firstId("enterprise"));
            }
            result.putIfAbsent("status", "not_started");
        }
        if ("carbon_factor".equals(table)) {
            result.putIfAbsent("energy", "electricity");
            result.putIfAbsent("unit", "kgCO2/kWh");
            result.putIfAbsent("region", "default");
            result.putIfAbsent("status", "enabled");
        }
        if ("sys_user".equals(table)) {
            result.putIfAbsent("password", "123456");
            result.putIfAbsent("status", "enabled");
        }
        if ("sys_role".equals(table)) {
            result.putIfAbsent("code", generatedNo("ROLE"));
            result.putIfAbsent("status", "enabled");
        }
        if ("dict_type".equals(table)) {
            result.putIfAbsent("code", generatedNo("DICT"));
            result.putIfAbsent("status", "enabled");
        }
        if ("check_task".equals(table) && body.containsKey("objectType") && body.containsKey("objectName")) {
            String objectType = normalizeObjectType(String.valueOf(body.get("objectType")));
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

    private String normalizeObjectType(String value) {
        if ("建筑".equals(value) || "building".equals(value)) return "building";
        if ("企业".equals(value) || "enterprise".equals(value)) return "enterprise";
        return value;
    }

    private Long firstId(String table) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM " + table + " WHERE deleted = 0 ORDER BY id LIMIT 1", Long.class);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private String generatedNo(String prefix) {
        return prefix + "-" + System.currentTimeMillis();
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
        if ("sys_user".equals(table)) {
            if ("name".equals(input)) return "username";
            if ("realName".equals(input)) return "real_name";
            if ("password".equals(input)) return "password_hash";
            if ("status".equals(input)) return "status_code";
            if ("role".equals(input) || "lastLogin".equals(input)) return null;
        }
        if ("sys_role".equals(table)) {
            if ("status".equals(input)) return "status_code";
            if ("users".equals(input) || "menuCount".equals(input) || "permissions".equals(input)) return null;
        }
        if ("dict_type".equals(table)) {
            if ("status".equals(input)) return "status_code";
            if ("values".equals(input) || "itemCount".equals(input)) return null;
        }
        String snake = toSnake(input);
        return snake == null ? null : snake.toLowerCase(Locale.ROOT);
    }
}
