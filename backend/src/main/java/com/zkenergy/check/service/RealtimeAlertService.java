package com.zkenergy.check.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RealtimeAlertService {
    private static final Logger log = LoggerFactory.getLogger(RealtimeAlertService.class);
    private final JdbcTemplate jdbcTemplate;

    public RealtimeAlertService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Scheduled(cron = "${alerts.realtime-detection-cron:0 20 2 * * *}", zone = "Asia/Shanghai")
    public void scheduledDetectLatestData() {
        try {
            Map<String, Object> result = detectLatestData();
            log.info("Realtime alert detection finished: {}", result);
        } catch (Exception ex) {
            log.warn("Realtime alert detection failed: {}", ex.getMessage(), ex);
        }
    }

    @Transactional
    public Map<String, Object> detectLatestData() {
        Date latest = jdbcTemplate.queryForObject("SELECT MAX(DATE(data_time)) FROM energy_data WHERE deleted = 0", Date.class);
        if (latest == null) {
            return Map.of("detectedDate", "", "objectCount", 0, "ruleCount", 0, "alertCount", 0, "message", "暂无实时数据");
        }
        return detectForDate(latest.toLocalDate());
    }

    @Transactional
    public Map<String, Object> detectForDate(LocalDate detectedDate) {
        List<Map<String, Object>> objects = jdbcTemplate.queryForList(
                "SELECT object_type, building_id, enterprise_id FROM energy_data " +
                        "WHERE deleted = 0 AND DATE(data_time) = ? GROUP BY object_type, building_id, enterprise_id",
                Date.valueOf(detectedDate));
        List<Map<String, Object>> rules = jdbcTemplate.queryForList(
                "SELECT * FROM diagnosis_rule WHERE deleted = 0 AND enabled = 1 ORDER BY id").stream()
                .filter(this::realtimeSupportedRule)
                .collect(Collectors.toList());
        softDeleteRealtimeAlerts(detectedDate);
        int alertCount = 0;
        for (Map<String, Object> object : objects) {
            ObjectRef ref = objectRef(object);
            if (ref.objectId == null || !StringUtils.hasText(ref.objectType)) continue;
            long taskId = ensureMonitorTask(ref, detectedDate);
            Metrics metrics = metrics(ref, detectedDate);
            for (Map<String, Object> rule : rules) {
                if (!applies(rule, ref.objectType)) continue;
                Hit hit = evaluate(rule, ref, metrics);
                if (!hit.matched) continue;
                upsertAlert(taskId, ref, rule, hit, detectedDate);
                alertCount++;
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("detectedDate", detectedDate.toString());
        result.put("objectCount", objects.size());
        result.put("ruleCount", rules.size());
        result.put("alertCount", alertCount);
        result.put("message", "已完成实时异常检测，命中 " + alertCount + " 条异常");
        return result;
    }

    private boolean realtimeSupportedRule(Map<String, Object> rule) {
        String code = value(rule.get("code")).toUpperCase(Locale.ROOT);
        return List.of("E01", "E02", "E03", "E05", "E06", "W01", "W02", "W03", "W04", "B01", "B05", "C01", "C02").contains(code);
    }

    private void softDeleteRealtimeAlerts(LocalDate date) {
        jdbcTemplate.update(
                "UPDATE diagnosis_alert SET deleted = 1, updated_at = CURRENT_TIMESTAMP " +
                        "WHERE alert_no LIKE ? AND remark = '实时数据自动检测'",
                "RT" + date.toString().replace("-", "") + "-%");
    }

    private ObjectRef objectRef(Map<String, Object> row) {
        ObjectRef ref = new ObjectRef();
        ref.objectType = value(row.get("object_type"));
        if ("enterprise".equals(ref.objectType)) {
            ref.enterpriseId = number(row.get("enterprise_id"));
            ref.objectId = ref.enterpriseId;
        } else {
            ref.objectType = "building";
            ref.buildingId = number(row.get("building_id"));
            ref.objectId = ref.buildingId;
        }
        return ref;
    }

    private boolean applies(Map<String, Object> rule, String objectType) {
        String scope = value(rule.get("object_scope_code"));
        String category = value(rule.get("category_code"));
        if (StringUtils.hasText(scope) && !"all".equals(scope) && !objectType.equals(scope)) return false;
        if ("building".equals(category) && !"building".equals(objectType)) return false;
        if ("enterprise".equals(category) && !"enterprise".equals(objectType)) return false;
        return true;
    }

    private long ensureMonitorTask(ObjectRef ref, LocalDate date) {
        String taskNo = "RT-" + date.toString().replace("-", "") + "-" + ("enterprise".equals(ref.objectType) ? "E" : "B") + "-" + ref.objectId;
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM check_task WHERE task_no = ? LIMIT 1", Long.class, taskNo);
        if (!ids.isEmpty()) return ids.get(0);
        String name = objectName(ref) + "实时异常检测";
        jdbcTemplate.update(
                "INSERT INTO check_task (task_no, name, object_type, building_id, enterprise_id, start_date, end_date, status_code, score, grade_code, started_at, finished_at, creator_id, deleted, remark) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, 'completed', 0, 'C', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 3, 1, '实时异常检测隐藏任务')",
                taskNo,
                name,
                ref.objectType,
                ref.buildingId,
                ref.enterpriseId,
                Date.valueOf(date),
                Date.valueOf(date));
        Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return id == null ? 0L : id;
    }

    private Metrics metrics(ObjectRef ref, LocalDate date) {
        String idColumn = "enterprise".equals(ref.objectType) ? "enterprise_id" : "building_id";
        Map<String, Object> daily = jdbcTemplate.queryForMap(
                "SELECT COALESCE(SUM(electricity),0) electricity, COALESCE(SUM(water),0) water, COALESCE(SUM(gas),0) gas " +
                        "FROM energy_daily_stat WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? AND stat_date = ?",
                ref.objectType,
                ref.objectId,
                Date.valueOf(date));
        Map<String, Object> prev = jdbcTemplate.queryForMap(
                "SELECT COALESCE(AVG(electricity),0) electricity_avg, COALESCE(AVG(water),0) water_avg " +
                        "FROM energy_daily_stat WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? AND stat_date >= ? AND stat_date < ?",
                ref.objectType,
                ref.objectId,
                Date.valueOf(date.minusDays(7)),
                Date.valueOf(date));
        Map<String, Object> month = jdbcTemplate.queryForMap(
                "SELECT COALESCE(SUM(electricity),0) electricity, COALESCE(SUM(water),0) water " +
                        "FROM energy_daily_stat WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? AND stat_date >= ? AND stat_date <= ?",
                ref.objectType,
                ref.objectId,
                Date.valueOf(date.withDayOfMonth(1)),
                Date.valueOf(date));
        Map<String, Object> hourly = jdbcTemplate.queryForMap(
                "SELECT COALESCE(SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value ELSE 0 END),0) electricity, " +
                        "COALESCE(SUM(CASE WHEN energy_type_code = 'electricity' AND (HOUR(data_time) >= 22 OR HOUR(data_time) < 6) THEN data_value ELSE 0 END),0) night_electricity, " +
                        "COALESCE(SUM(CASE WHEN energy_type_code = 'electricity' AND DAYOFWEEK(data_time) IN (1,7) THEN data_value ELSE 0 END),0) weekend_electricity, " +
                        "COALESCE(SUM(CASE WHEN energy_type_code = 'water' THEN data_value ELSE 0 END),0) water, " +
                        "COALESCE(SUM(CASE WHEN energy_type_code = 'water' AND (HOUR(data_time) >= 22 OR HOUR(data_time) < 6) THEN data_value ELSE 0 END),0) night_water, " +
                        "COALESCE(SUM(CASE WHEN energy_type_code = 'water' AND DAYOFWEEK(data_time) IN (1,7) THEN data_value ELSE 0 END),0) weekend_water " +
                        "FROM energy_data WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? AND data_time BETWEEN ? AND ?",
                ref.objectType,
                ref.objectId,
                Timestamp.valueOf(date.minusDays(6).atStartOfDay()),
                Timestamp.valueOf(date.atTime(23, 59, 59)));
        Metrics metrics = new Metrics();
        metrics.electricity = decimal(daily.get("electricity"));
        metrics.water = decimal(daily.get("water"));
        metrics.gas = decimal(daily.get("gas"));
        metrics.prevElectricityAvg = decimal(prev.get("electricity_avg"));
        metrics.prevWaterAvg = decimal(prev.get("water_avg"));
        metrics.monthElectricity = decimal(month.get("electricity"));
        metrics.monthWater = decimal(month.get("water"));
        metrics.nightElectricityRatio = ratio(decimal(hourly.get("night_electricity")), decimal(hourly.get("electricity")));
        metrics.weekendElectricityRatio = ratio(decimal(hourly.get("weekend_electricity")), decimal(hourly.get("electricity")));
        metrics.nightWaterRatio = ratio(decimal(hourly.get("night_water")), decimal(hourly.get("water")));
        metrics.weekendWaterRatio = ratio(decimal(hourly.get("weekend_water")), decimal(hourly.get("water")));
        metrics.electricityIncreaseRatio = increaseRatio(metrics.electricity, metrics.prevElectricityAvg);
        metrics.waterIncreaseRatio = increaseRatio(metrics.water, metrics.prevWaterAvg);
        metrics.nightWaterDays = consecutiveNightWaterDays(ref, date);
        metrics.maxElectricityRunHours = maxConsecutivePositiveHours(ref, date, "electricity");
        metrics.maxWaterRunHours = maxConsecutivePositiveHours(ref, date, "water");
        BigDecimal area = objectArea(ref);
        BigDecimal output = objectOutput(ref);
        metrics.unitAreaElectricity = area.signum() > 0 ? metrics.monthElectricity.divide(area, 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        metrics.unitAreaWater = area.signum() > 0 ? metrics.monthWater.divide(area, 4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        metrics.unitOutputElectricity = output.signum() > 0 ? metrics.monthElectricity.divide(output, 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        return metrics;
    }

    private Hit evaluate(Map<String, Object> rule, ObjectRef ref, Metrics metrics) {
        String code = value(rule.get("code")).toUpperCase(Locale.ROOT);
        String text = (value(rule.get("name")) + value(rule.get("logic_text")) + value(rule.get("category_code"))).toLowerCase(Locale.ROOT);
        BigDecimal threshold = decimal(rule.get("threshold_value"));
        if ("W01".equals(code) || text.contains("夜间最小流量") || text.contains("漏")) {
            return hit(BigDecimal.valueOf(metrics.nightWaterDays).compareTo(threshold) >= 0, BigDecimal.valueOf(metrics.nightWaterDays), threshold, "连续" + metrics.nightWaterDays + "天夜间存在用水，达到或超过阈值" + threshold + "天", "开展水管网排查并增加分区水表", rule);
        }
        if ("W02".equals(code) || text.contains("用水突增")) {
            return hit(metrics.waterIncreaseRatio.compareTo(threshold) > 0, metrics.waterIncreaseRatio, threshold, "当日用水较前7日均值增长" + metrics.waterIncreaseRatio + "%，高于阈值" + threshold + "%", "核查补水、清洗、漏损或非常规用水", rule);
        }
        if ("W03".equals(code) || text.contains("周末用水")) {
            return hit(metrics.weekendWaterRatio.compareTo(threshold) > 0, metrics.weekendWaterRatio, threshold, "近7日周末用水占比" + metrics.weekendWaterRatio + "%，高于阈值" + threshold + "%", "复核周末用水计划和管网漏损风险", rule);
        }
        if ("W04".equals(code) || text.contains("连续高流量")) {
            return hit(BigDecimal.valueOf(metrics.maxWaterRunHours).compareTo(threshold) > 0, BigDecimal.valueOf(metrics.maxWaterRunHours), threshold, "当日连续用水时长" + metrics.maxWaterRunHours + "小时，高于阈值" + threshold + "小时", "检查阀门、补水系统和高流量设备", rule);
        }
        if ("E06".equals(code) || text.contains("连续运行")) {
            return hit(BigDecimal.valueOf(metrics.maxElectricityRunHours).compareTo(threshold) > 0, BigDecimal.valueOf(metrics.maxElectricityRunHours), threshold, "当日连续用电运行" + metrics.maxElectricityRunHours + "小时，高于阈值" + threshold + "小时", "核查连续运行设备和启停计划", rule);
        }
        if ("E01".equals(code) || "E05".equals(code) || "C01".equals(code) || text.contains("夜间") || text.contains("夜")) {
            return hit(metrics.nightElectricityRatio.compareTo(threshold) > 0, metrics.nightElectricityRatio, threshold, "近7日夜间用电占比" + metrics.nightElectricityRatio + "%，高于阈值" + threshold + "%", "核查空调、照明或生产设备是否在非工作时段运行", rule);
        }
        if ("E02".equals(code) || "B04".equals(code) || text.contains("周末") || text.contains("节假日")) {
            return hit(metrics.weekendElectricityRatio.compareTo(threshold) > 0, metrics.weekendElectricityRatio, threshold, "近7日周末用电占比" + metrics.weekendElectricityRatio + "%，高于阈值" + threshold + "%", "复核运行排班和周末设备启停策略", rule);
        }
        if ("E03".equals(code) || text.contains("用电突增")) {
            return hit(metrics.electricityIncreaseRatio.compareTo(threshold) > 0, metrics.electricityIncreaseRatio, threshold, "当日用电较前7日均值增长" + metrics.electricityIncreaseRatio + "%，高于阈值" + threshold + "%", "核查当日负荷变化、设备启停和异常运行情况", rule);
        }
        if ("B01".equals(code) || text.contains("单位面积电耗")) {
            return hit(metrics.unitAreaElectricity.compareTo(threshold) > 0, metrics.unitAreaElectricity, threshold, "本月累计单位面积电耗" + metrics.unitAreaElectricity + "kWh/m2，高于阈值" + threshold, "检查空调、照明和重点设备能效", rule);
        }
        if ("B05".equals(code) || text.contains("水耗强度")) {
            return hit(metrics.unitAreaWater.compareTo(threshold) > 0, metrics.unitAreaWater, threshold, "本月累计单位面积水耗" + metrics.unitAreaWater + "m3/m2，高于阈值" + threshold, "核查用水强度和管网漏损", rule);
        }
        if ("C02".equals(code) || text.contains("单位产值")) {
            return hit(metrics.unitOutputElectricity.compareTo(threshold) > 0, metrics.unitOutputElectricity, threshold, "本月累计单位产值电耗" + metrics.unitOutputElectricity + "，高于阈值" + threshold, "检查生产设备负载和空压系统运行效率", rule);
        }
        if (text.contains("水")) {
            return hit(metrics.water.compareTo(threshold) > 0, metrics.water, threshold, "当日用水量" + metrics.water + "m3，高于规则阈值" + threshold, "结合用水计划和现场情况复核", rule);
        }
        return hit(metrics.electricity.compareTo(threshold) > 0, metrics.electricity, threshold, "当日用电量" + metrics.electricity + "kWh，高于规则阈值" + threshold, "结合负荷计划和现场情况复核", rule);
    }

    private void upsertAlert(long taskId, ObjectRef ref, Map<String, Object> rule, Hit hit, LocalDate date) {
        String ruleCode = value(rule.get("code"));
        String prefix = "enterprise".equals(ref.objectType) ? "E" : "B";
        String alertNo = "RT" + date.toString().replace("-", "") + "-" + ruleCode + "-" + prefix + ref.objectId;
        jdbcTemplate.update(
                "INSERT INTO diagnosis_alert (alert_no, check_task_id, rule_id, object_type, building_id, enterprise_id, alert_type_code, occurred_at, severity_code, basis, suggestion, status_code, remark) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'pending', '实时数据自动检测') " +
                        "ON DUPLICATE KEY UPDATE check_task_id = VALUES(check_task_id), rule_id = VALUES(rule_id), object_type = VALUES(object_type), " +
                        "building_id = VALUES(building_id), enterprise_id = VALUES(enterprise_id), alert_type_code = VALUES(alert_type_code), occurred_at = VALUES(occurred_at), " +
                        "severity_code = VALUES(severity_code), basis = VALUES(basis), suggestion = VALUES(suggestion), deleted = 0, remark = VALUES(remark), updated_at = CURRENT_TIMESTAMP",
                alertNo,
                taskId,
                number(rule.get("id")),
                ref.objectType,
                ref.buildingId,
                ref.enterpriseId,
                alertType(rule),
                Timestamp.valueOf(LocalDateTime.of(date, java.time.LocalTime.of(10, 0))),
                hit.severity,
                hit.basis,
                StringUtils.hasText(value(rule.get("suggestion_template"))) ? value(rule.get("suggestion_template")) : hit.suggestion);
    }

    private int consecutiveNightWaterDays(ObjectRef ref, LocalDate date) {
        String idColumn = "enterprise".equals(ref.objectType) ? "enterprise_id" : "building_id";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT DATE(data_time) day, SUM(data_value) night_water FROM energy_data " +
                        "WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? AND energy_type_code = 'water' " +
                        "AND (HOUR(data_time) >= 22 OR HOUR(data_time) < 6) AND data_time BETWEEN ? AND ? " +
                        "GROUP BY DATE(data_time) ORDER BY day DESC",
                ref.objectType,
                ref.objectId,
                Timestamp.valueOf(date.minusDays(14).atStartOfDay()),
                Timestamp.valueOf(date.atTime(23, 59, 59)));
        int days = 0;
        for (Map<String, Object> row : rows) {
            if (decimal(row.get("night_water")).signum() <= 0) break;
            days++;
        }
        return days;
    }

    private int maxConsecutivePositiveHours(ObjectRef ref, LocalDate date, String energyType) {
        String idColumn = "enterprise".equals(ref.objectType) ? "enterprise_id" : "building_id";
        List<BigDecimal> values = jdbcTemplate.queryForList(
                "SELECT SUM(data_value) value FROM energy_data WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? " +
                        "AND energy_type_code = ? AND data_time BETWEEN ? AND ? GROUP BY DATE_FORMAT(data_time, '%Y-%m-%d %H') ORDER BY MIN(data_time)",
                BigDecimal.class,
                ref.objectType,
                ref.objectId,
                energyType,
                Timestamp.valueOf(date.atStartOfDay()),
                Timestamp.valueOf(date.atTime(23, 59, 59)));
        int current = 0;
        int max = 0;
        for (BigDecimal value : values) {
            if (decimal(value).signum() > 0) {
                current++;
                max = Math.max(max, current);
            } else {
                current = 0;
            }
        }
        return max;
    }

    private BigDecimal objectArea(ObjectRef ref) {
        if (ref.objectId == null) return BigDecimal.ZERO;
        String table = "enterprise".equals(ref.objectType) ? "enterprise" : "building";
        return decimal(jdbcTemplate.queryForObject("SELECT COALESCE(area,0) FROM " + table + " WHERE id = ?", BigDecimal.class, ref.objectId));
    }

    private BigDecimal objectOutput(ObjectRef ref) {
        if (!"enterprise".equals(ref.objectType) || ref.enterpriseId == null) return BigDecimal.ZERO;
        return decimal(jdbcTemplate.queryForObject("SELECT COALESCE(output_value,0) FROM enterprise WHERE id = ?", BigDecimal.class, ref.enterpriseId));
    }

    private String objectName(ObjectRef ref) {
        String table = "enterprise".equals(ref.objectType) ? "enterprise" : "building";
        List<String> names = jdbcTemplate.queryForList("SELECT name FROM " + table + " WHERE id = ? LIMIT 1", String.class, ref.objectId);
        return names.isEmpty() ? ref.objectType + ref.objectId : names.get(0);
    }

    private Hit hit(boolean matched, BigDecimal value, BigDecimal threshold, String basis, String suggestion, Map<String, Object> rule) {
        Hit hit = new Hit();
        hit.matched = matched;
        hit.value = value;
        hit.threshold = threshold;
        hit.basis = basis;
        hit.suggestion = suggestion;
        String ruleSeverity = value(rule.get("severity_code"));
        hit.severity = StringUtils.hasText(ruleSeverity) ? ruleSeverity : value.compareTo(threshold.multiply(new BigDecimal("1.4"))) > 0 ? "serious" : "medium";
        return hit;
    }

    private String alertType(Map<String, Object> rule) {
        String text = value(rule.get("category_code")) + value(rule.get("energy_type_code")) + value(rule.get("name"));
        if (text.contains("water") || text.contains("水")) return "water";
        if (text.contains("enterprise") || text.contains("企业")) return "enterprise";
        if (text.contains("building") || text.contains("建筑")) return "building";
        return "electricity";
    }

    private BigDecimal ratio(BigDecimal part, BigDecimal total) {
        if (total == null || total.signum() == 0) return BigDecimal.ZERO;
        return part.multiply(new BigDecimal("100")).divide(total, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal increaseRatio(BigDecimal current, BigDecimal baseline) {
        if (baseline == null || baseline.signum() == 0) return BigDecimal.ZERO;
        return current.subtract(baseline).multiply(new BigDecimal("100")).divide(baseline, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return BigDecimal.valueOf(((Number) value).doubleValue());
        if (value != null && StringUtils.hasText(String.valueOf(value))) return new BigDecimal(String.valueOf(value));
        return BigDecimal.ZERO;
    }

    private Long number(Object value) {
        if (value instanceof Number) return ((Number) value).longValue();
        if (value == null || !StringUtils.hasText(String.valueOf(value))) return null;
        return Long.parseLong(String.valueOf(value));
    }

    private String value(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static class ObjectRef {
        String objectType;
        Long buildingId;
        Long enterpriseId;
        Long objectId;
    }

    private static class Metrics {
        BigDecimal electricity = BigDecimal.ZERO;
        BigDecimal water = BigDecimal.ZERO;
        BigDecimal gas = BigDecimal.ZERO;
        BigDecimal prevElectricityAvg = BigDecimal.ZERO;
        BigDecimal prevWaterAvg = BigDecimal.ZERO;
        BigDecimal monthElectricity = BigDecimal.ZERO;
        BigDecimal monthWater = BigDecimal.ZERO;
        BigDecimal nightElectricityRatio = BigDecimal.ZERO;
        BigDecimal weekendElectricityRatio = BigDecimal.ZERO;
        BigDecimal nightWaterRatio = BigDecimal.ZERO;
        BigDecimal weekendWaterRatio = BigDecimal.ZERO;
        BigDecimal electricityIncreaseRatio = BigDecimal.ZERO;
        BigDecimal waterIncreaseRatio = BigDecimal.ZERO;
        BigDecimal unitAreaElectricity = BigDecimal.ZERO;
        BigDecimal unitAreaWater = BigDecimal.ZERO;
        BigDecimal unitOutputElectricity = BigDecimal.ZERO;
        int nightWaterDays;
        int maxElectricityRunHours;
        int maxWaterRunHours;
    }

    private static class Hit {
        boolean matched;
        BigDecimal value;
        BigDecimal threshold;
        String basis;
        String suggestion;
        String severity;
    }
}
