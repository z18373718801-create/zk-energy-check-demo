package com.zkenergy.check.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DiagnosisService {
    private static final LocalDate DISPLAY_END_DATE = LocalDate.of(2026, 6, 25);
    private final JdbcTemplate jdbcTemplate;
    private final MapService mapService;

    public DiagnosisService(JdbcTemplate jdbcTemplate, MapService mapService) {
        this.jdbcTemplate = jdbcTemplate;
        this.mapService = mapService;
    }

    @Transactional
    public Map<String, Object> createTask(Map<String, Object> body) {
        String objectType = string(body.getOrDefault("objectType", "building"));
        Long buildingId = number(body.get("buildingId"));
        Long enterpriseId = number(body.get("enterpriseId"));
        String objectName = string(body.get("objectName"));
        if (buildingId == null && enterpriseId == null && StringUtils.hasText(objectName)) {
            Long resolved = resolveObjectId(objectType, objectName);
            if ("enterprise".equals(objectType)) enterpriseId = resolved;
            else buildingId = resolved;
        }
        if ("enterprise".equals(objectType)) buildingId = null;
        else enterpriseId = null;
        String name = string(body.get("name"));
        if (!StringUtils.hasText(name)) {
            name = (StringUtils.hasText(objectName) ? objectName : "用能对象") + "能效体检任务";
        }
        LocalDate start = parseDate(body.get("startDate"), LocalDate.of(2026, 1, 1));
        LocalDate latestDate = latestDataDate();
        LocalDate end = parseDate(body.get("endDate"), latestDate);
        if (end.isAfter(latestDate)) end = latestDate;
        String taskNo = "TASK" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
        Long finalBuildingId = buildingId;
        Long finalEnterpriseId = enterpriseId;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        String finalName = name;
        LocalDate finalEnd = end;
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO check_task (task_no, name, object_type, building_id, enterprise_id, start_date, end_date, status_code, score, grade_code, started_at, creator_id) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, 'not_started', 0, 'C', CURRENT_TIMESTAMP, 3)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, taskNo);
            ps.setString(2, finalName);
            ps.setString(3, objectType);
            if (finalBuildingId == null) ps.setNull(4, java.sql.Types.BIGINT); else ps.setLong(4, finalBuildingId);
            if (finalEnterpriseId == null) ps.setNull(5, java.sql.Types.BIGINT); else ps.setLong(5, finalEnterpriseId);
            ps.setDate(6, Date.valueOf(start));
            ps.setDate(7, Date.valueOf(finalEnd));
            return ps;
        }, keyHolder);
        Long id = keyHolder.getKey() == null ? 0L : keyHolder.getKey().longValue();
        return task(id);
    }

    @Transactional
    public Map<String, Object> runTask(long taskId) {
        Map<String, Object> task = rawTask(taskId);
        String objectType = string(task.get("object_type"));
        Long buildingId = number(task.get("building_id"));
        Long enterpriseId = number(task.get("enterprise_id"));
        LocalDate start = date(task.get("start_date"), LocalDate.of(2026, 1, 1));
        LocalDate latestDate = latestDataDate();
        LocalDate end = date(task.get("end_date"), latestDate);
        if (end.isAfter(latestDate)) end = latestDate;

        jdbcTemplate.update("UPDATE check_rule_hit SET deleted = 1 WHERE check_task_id = ?", taskId);
        jdbcTemplate.update("UPDATE diagnosis_alert SET deleted = 1 WHERE check_task_id = ?", taskId);
        jdbcTemplate.update("UPDATE project_suggestion SET deleted = 1 WHERE check_task_id = ?", taskId);

        Metrics metrics = metrics(objectType, buildingId, enterpriseId, start, end);
        List<Map<String, Object>> rules = jdbcTemplate.queryForList("SELECT * FROM diagnosis_rule WHERE deleted = 0 AND enabled = 1 ORDER BY id");
        List<Long> alertIds = new ArrayList<>();
        int serious = 0;
        int medium = 0;
        int normal = 0;
        for (Map<String, Object> rule : rules) {
            Hit hit = evaluate(rule, objectType, metrics);
            if (!hit.hit) {
                continue;
            }
            String severity = StringUtils.hasText(hit.severity) ? hit.severity : string(rule.getOrDefault("severity_code", "medium"));
            if ("serious".equals(severity)) serious++;
            else if ("medium".equals(severity)) medium++;
            else normal++;
            insertRuleHit(taskId, rule, hit, severity, end);
            long alertId = insertAlert(taskId, task, rule, hit, severity, objectType, buildingId, enterpriseId, end);
            alertIds.add(alertId);
        }
        int score = Math.max(60, 94 - serious * 14 - medium * 9 - normal * 5);
        String grade = score >= 90 ? "A" : score >= 80 ? "B" : score >= 70 ? "C" : "D";
        String qualityGrade = metrics.total.signum() > 0 ? "A" : "C";
        String summary = "本次诊断共命中" + alertIds.size() + "项规则，综合评分" + score + "分，建议优先处理夜间基荷、用水漏损和重点设备运行策略。";
        upsertResult(taskId, score, grade, qualityGrade, summary);
        jdbcTemplate.update("UPDATE check_task SET status_code = 'completed', score = ?, grade_code = ?, finished_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                score, grade, taskId);
        for (Long alertId : alertIds) {
            insertSuggestion(taskId, alertId, objectType, buildingId, enterpriseId, metrics);
        }
        return result(taskId);
    }

    public Map<String, Object> result(long taskId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("task", task(taskId));
        List<Map<String, Object>> checkResults = jdbcTemplate.queryForList(
                "SELECT id, score, grade_code AS grade, quality_grade_code AS qualityGrade, summary, DATE_FORMAT(generated_at, '%Y-%m-%d %H:%i') AS generatedAt " +
                        "FROM check_result WHERE check_task_id = ? AND deleted = 0",
                taskId);
        result.put("result", checkResults.isEmpty() ? Map.of() : checkResults.get(0));
        result.put("ruleHits", jdbcTemplate.queryForList(
                "SELECT h.id, r.code AS ruleCode, r.name AS ruleName, h.hit_value AS hitValue, h.threshold_value AS thresholdValue, h.basis, " +
                        "CASE h.severity_code WHEN 'serious' THEN '严重' WHEN 'medium' THEN '中等' ELSE '一般' END AS level, DATE_FORMAT(h.hit_time, '%Y-%m-%d %H:%i') AS hitTime " +
                        "FROM check_rule_hit h LEFT JOIN diagnosis_rule r ON r.id = h.rule_id WHERE h.check_task_id = ? AND h.deleted = 0 ORDER BY h.id",
                taskId));
        result.put("alerts", mapService.list("diagnosis_alert", "id").stream().filter(row -> String.valueOf(taskId).equals(String.valueOf(row.get("checkTaskId")))).collect(Collectors.toList()));
        result.put("suggestions", mapService.list("project_suggestion", "id").stream().filter(row -> String.valueOf(taskId).equals(String.valueOf(row.get("checkTaskId")))).collect(Collectors.toList()));
        return result;
    }

    public Map<String, Object> task(long taskId) {
        List<Map<String, Object>> rows = mapService.list("check_task", "id");
        return rows.stream().filter(row -> String.valueOf(taskId).equals(String.valueOf(row.get("id")))).findFirst().orElse(Map.of());
    }

    private void insertRuleHit(long taskId, Map<String, Object> rule, Hit hit, String severity, LocalDate occurredDate) {
        jdbcTemplate.update(
                "INSERT INTO check_rule_hit (check_task_id, rule_id, hit_time, hit_value, threshold_value, basis, severity_code) VALUES (?, ?, ?, ?, ?, ?, ?)",
                taskId,
                rule.get("id"),
                Timestamp.valueOf(LocalDateTime.of(occurredDate, java.time.LocalTime.of(10, 0))),
                hit.value,
                hit.threshold,
                hit.basis,
                severity);
    }

    private long insertAlert(long taskId, Map<String, Object> task, Map<String, Object> rule, Hit hit, String severity, String objectType, Long buildingId, Long enterpriseId, LocalDate occurredDate) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO diagnosis_alert (alert_no, check_task_id, rule_id, object_type, building_id, enterprise_id, alert_type_code, occurred_at, severity_code, basis, suggestion, status_code) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'pending')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, "ALERT-" + taskId + "-" + rule.get("id") + "-" + System.currentTimeMillis());
            ps.setLong(2, taskId);
            ps.setLong(3, number(rule.get("id")));
            ps.setString(4, objectType);
            if (buildingId == null) ps.setNull(5, java.sql.Types.BIGINT); else ps.setLong(5, buildingId);
            if (enterpriseId == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, enterpriseId);
            ps.setString(7, alertType(rule));
            ps.setTimestamp(8, Timestamp.valueOf(LocalDateTime.of(occurredDate, java.time.LocalTime.of(10, 0))));
            ps.setString(9, severity);
            ps.setString(10, hit.basis);
            ps.setString(11, StringUtils.hasText(string(rule.get("suggestion_template"))) ? string(rule.get("suggestion_template")) : hit.suggestion);
            return ps;
        }, keyHolder);
        return keyHolder.getKey() == null ? 0L : keyHolder.getKey().longValue();
    }

    private void insertSuggestion(long taskId, long alertId, String objectType, Long buildingId, Long enterpriseId, Metrics metrics) {
        String type = metrics.water.compareTo(metrics.electricity.divide(new BigDecimal("50"), 4, RoundingMode.HALF_UP)) > 0 ? "water_leakage" : "ac_optimization";
        String name = "water_leakage".equals(type) ? "水管网漏损治理项目" : "空调运行策略优化项目";
        BigDecimal saving = "water_leakage".equals(type) ? metrics.water.multiply(new BigDecimal("0.08")) : metrics.electricity.multiply(new BigDecimal("0.06"));
        jdbcTemplate.update(
                "INSERT INTO project_suggestion (project_no, name, source_alert_id, check_task_id, object_type, building_id, enterprise_id, project_type_code, measure_code, investment_level_code, saving_potential_code, estimated_saving, estimated_saving_unit, estimated_rate, payback_period, partner, service_mode_code, priority_code, status_code) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'system_optimization', 'medium', 'high', ?, ?, 8.5, 1.6, '本地节能服务商', 'service', 'high', 'pending')",
                "PRJ-" + taskId + "-" + alertId,
                name,
                alertId,
                taskId,
                objectType,
                buildingId,
                enterpriseId,
                type,
                saving.setScale(2, RoundingMode.HALF_UP),
                "water_leakage".equals(type) ? "m3" : "kWh");
    }

    private void upsertResult(long taskId, int score, String grade, String qualityGrade, String summary) {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM check_result WHERE check_task_id = ? AND deleted = 0", Long.class, taskId);
        if (count != null && count > 0) {
            jdbcTemplate.update("UPDATE check_result SET score = ?, grade_code = ?, quality_grade_code = ?, summary = ?, generated_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE check_task_id = ? AND deleted = 0",
                    score, grade, qualityGrade, summary, taskId);
        } else {
            jdbcTemplate.update("INSERT INTO check_result (check_task_id, score, grade_code, quality_grade_code, summary, generated_at) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                    taskId, score, grade, qualityGrade, summary);
        }
    }

    private Hit evaluate(Map<String, Object> rule, String objectType, Metrics metrics) {
        String text = (string(rule.get("name")) + " " + string(rule.get("logic_text")) + " " + string(rule.get("category_code"))).toLowerCase(Locale.ROOT);
        BigDecimal threshold = decimal(rule.get("threshold_value"), defaultThreshold(text, objectType));
        if (text.contains("夜")) {
            return hit(metrics.nightRatio.compareTo(threshold) > 0, metrics.nightRatio, threshold, "夜间用能占比达到" + metrics.nightRatio + "%，高于阈值" + threshold + "%", "建议核查夜间运行设备并优化非工作时段策略");
        }
        if (text.contains("周末")) {
            return hit(metrics.weekendRatio.compareTo(threshold) > 0, metrics.weekendRatio, threshold, "周末用能占比达到" + metrics.weekendRatio + "%，高于阈值" + threshold + "%", "建议复核周末运行计划和设备启停策略");
        }
        if (text.contains("水") || text.contains("漏")) {
            return hit(metrics.waterNightRatio.compareTo(threshold) > 0, metrics.waterNightRatio, threshold, "夜间用水占比达到" + metrics.waterNightRatio + "%，存在漏损或非常规用水风险", "建议开展水管网排查并补充重点水表");
        }
        if (text.contains("面积") || text.contains("building")) {
            return hit(metrics.unitAreaElectricity.compareTo(threshold) > 0, metrics.unitAreaElectricity, threshold, "单位面积电耗为" + metrics.unitAreaElectricity + "kWh/m2，高于同类阈值", "建议检查空调、照明和重点设备能效");
        }
        if (text.contains("产值") || text.contains("enterprise")) {
            return hit(metrics.unitOutputElectricity.compareTo(threshold) > 0, metrics.unitOutputElectricity, threshold, "单位产值电耗为" + metrics.unitOutputElectricity + "kWh/万元，高于阈值", "建议检查生产设备负载和空压系统运行效率");
        }
        return hit(metrics.total.compareTo(threshold) > 0, metrics.total, threshold, "周期综合用能为" + metrics.total + "，高于规则阈值", "建议结合对象运行计划进行复核");
    }

    private BigDecimal defaultThreshold(String text, String objectType) {
        if (text.contains("夜")) return new BigDecimal("25");
        if (text.contains("周末")) return new BigDecimal("35");
        if (text.contains("水") || text.contains("漏")) return new BigDecimal("18");
        if (text.contains("产值") || "enterprise".equals(objectType)) return new BigDecimal("120");
        if (text.contains("面积") || "building".equals(objectType)) return new BigDecimal("80");
        return new BigDecimal("100000");
    }

    private Metrics metrics(String objectType, Long buildingId, Long enterpriseId, LocalDate start, LocalDate end) {
        String idColumn = "building".equals(objectType) ? "building_id" : "enterprise_id";
        Long objectId = "building".equals(objectType) ? buildingId : enterpriseId;
        Map<String, Object> monthly = jdbcTemplate.queryForMap(
                "SELECT COALESCE(SUM(electricity),0) electricity, COALESCE(SUM(water),0) water, COALESCE(SUM(gas),0) gas, COALESCE(SUM(carbon),0) carbon " +
                        "FROM energy_monthly_stat WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? AND stat_month BETWEEN ? AND ?",
                objectType, objectId, start.toString().substring(0, 7), end.toString().substring(0, 7));
        Map<String, Object> hourly = jdbcTemplate.queryForMap(
                "SELECT COALESCE(SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value ELSE 0 END),0) totalElectricity, " +
                        "COALESCE(SUM(CASE WHEN energy_type_code = 'electricity' AND (HOUR(data_time) >= 22 OR HOUR(data_time) < 6) THEN data_value ELSE 0 END),0) nightElectricity, " +
                        "COALESCE(SUM(CASE WHEN energy_type_code = 'electricity' AND DAYOFWEEK(data_time) IN (1,7) THEN data_value ELSE 0 END),0) weekendElectricity, " +
                        "COALESCE(SUM(CASE WHEN energy_type_code = 'water' THEN data_value ELSE 0 END),0) totalWater, " +
                        "COALESCE(SUM(CASE WHEN energy_type_code = 'water' AND (HOUR(data_time) >= 22 OR HOUR(data_time) < 6) THEN data_value ELSE 0 END),0) nightWater " +
                        "FROM energy_data WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? AND data_time BETWEEN ? AND ?",
                objectType, objectId, Timestamp.valueOf(start.atStartOfDay()), Timestamp.valueOf(end.atTime(23, 59, 59)));
        Metrics metrics = new Metrics();
        metrics.electricity = decimal(monthly.get("electricity"), BigDecimal.ZERO);
        metrics.water = decimal(monthly.get("water"), BigDecimal.ZERO);
        metrics.gas = decimal(monthly.get("gas"), BigDecimal.ZERO);
        metrics.total = metrics.electricity.add(metrics.water).add(metrics.gas);
        BigDecimal hourlyElectricity = decimal(hourly.get("totalElectricity"), metrics.electricity);
        BigDecimal nightElectricity = decimal(hourly.get("nightElectricity"), BigDecimal.ZERO);
        BigDecimal weekendElectricity = decimal(hourly.get("weekendElectricity"), BigDecimal.ZERO);
        BigDecimal hourlyWater = decimal(hourly.get("totalWater"), metrics.water);
        BigDecimal nightWater = decimal(hourly.get("nightWater"), BigDecimal.ZERO);
        metrics.nightRatio = ratio(nightElectricity, hourlyElectricity);
        metrics.weekendRatio = ratio(weekendElectricity, hourlyElectricity);
        metrics.waterNightRatio = ratio(nightWater, hourlyWater);
        BigDecimal area = objectArea(objectType, objectId);
        BigDecimal output = objectOutput(enterpriseId);
        metrics.unitAreaElectricity = area.signum() > 0 ? metrics.electricity.divide(area, 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        metrics.unitOutputElectricity = output.signum() > 0 ? metrics.electricity.divide(output, 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        return metrics;
    }

    private Map<String, Object> rawTask(long taskId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT * FROM check_task WHERE id = ? AND deleted = 0", taskId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("体检任务不存在");
        }
        return rows.get(0);
    }

    private Long resolveObjectId(String objectType, String objectName) {
        String table = "enterprise".equals(objectType) ? "enterprise" : "building";
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM " + table + " WHERE name = ? AND deleted = 0 LIMIT 1", Long.class, objectName);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private BigDecimal objectArea(String objectType, Long id) {
        if (id == null) return BigDecimal.ZERO;
        String table = "enterprise".equals(objectType) ? "enterprise" : "building";
        return decimal(jdbcTemplate.queryForObject("SELECT COALESCE(area,0) FROM " + table + " WHERE id = ?", BigDecimal.class, id), BigDecimal.ZERO);
    }

    private BigDecimal objectOutput(Long enterpriseId) {
        if (enterpriseId == null) return BigDecimal.ZERO;
        return decimal(jdbcTemplate.queryForObject("SELECT COALESCE(output_value,0) FROM enterprise WHERE id = ?", BigDecimal.class, enterpriseId), BigDecimal.ZERO);
    }

    private String alertType(Map<String, Object> rule) {
        String text = string(rule.get("category_code")) + string(rule.get("energy_type_code")) + string(rule.get("name"));
        if (text.contains("water") || text.contains("水")) return "water";
        if (text.contains("enterprise") || text.contains("企业")) return "enterprise";
        if (text.contains("building") || text.contains("建筑")) return "building";
        return "electricity";
    }

    private Hit hit(boolean matched, BigDecimal value, BigDecimal threshold, String basis, String suggestion) {
        Hit hit = new Hit();
        hit.hit = matched;
        hit.value = value;
        hit.threshold = threshold;
        hit.basis = basis;
        hit.suggestion = suggestion;
        hit.severity = value.compareTo(threshold.multiply(new BigDecimal("1.4"))) > 0 ? "serious" : "medium";
        return hit;
    }

    private BigDecimal ratio(BigDecimal part, BigDecimal total) {
        if (total == null || total.signum() == 0) return BigDecimal.ZERO;
        return part.multiply(new BigDecimal("100")).divide(total, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal decimal(Object value, BigDecimal fallback) {
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return BigDecimal.valueOf(((Number) value).doubleValue());
        if (value != null && StringUtils.hasText(String.valueOf(value))) return new BigDecimal(String.valueOf(value));
        return fallback;
    }

    private Long number(Object value) {
        if (value instanceof Number) return ((Number) value).longValue();
        if (value == null || !StringUtils.hasText(String.valueOf(value))) return null;
        return Long.parseLong(String.valueOf(value));
    }

    private String string(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private LocalDate parseDate(Object value, LocalDate fallback) {
        if (value == null || !StringUtils.hasText(String.valueOf(value))) return fallback;
        return LocalDate.parse(String.valueOf(value).substring(0, 10));
    }

    private LocalDate date(Object value, LocalDate fallback) {
        if (value instanceof Date) return ((Date) value).toLocalDate();
        return parseDate(value, fallback);
    }

    private LocalDate latestDataDate() {
        Date value = jdbcTemplate.queryForObject(
                "SELECT MAX(latest_date) FROM (" +
                        "SELECT DATE(MAX(data_time)) AS latest_date FROM energy_data WHERE deleted = 0 " +
                        "UNION ALL SELECT MAX(stat_date) AS latest_date FROM energy_daily_stat WHERE deleted = 0" +
                        ") t",
                Date.class);
        return value == null ? DISPLAY_END_DATE : value.toLocalDate();
    }

    private static class Metrics {
        BigDecimal electricity = BigDecimal.ZERO;
        BigDecimal water = BigDecimal.ZERO;
        BigDecimal gas = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal nightRatio = BigDecimal.ZERO;
        BigDecimal weekendRatio = BigDecimal.ZERO;
        BigDecimal waterNightRatio = BigDecimal.ZERO;
        BigDecimal unitAreaElectricity = BigDecimal.ZERO;
        BigDecimal unitOutputElectricity = BigDecimal.ZERO;
    }

    private static class Hit {
        boolean hit;
        BigDecimal value = BigDecimal.ZERO;
        BigDecimal threshold = BigDecimal.ZERO;
        String basis = "";
        String suggestion = "";
        String severity = "medium";
    }
}
