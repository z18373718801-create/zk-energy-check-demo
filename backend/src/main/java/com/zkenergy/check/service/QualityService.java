package com.zkenergy.check.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class QualityService {
    private final JdbcTemplate jdbcTemplate;

    public QualityService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Map<String, Object> runForImport(long importId) {
        Map<String, Object> record = jdbcTemplate.queryForMap("SELECT * FROM import_record WHERE id = ? AND deleted = 0", importId);
        jdbcTemplate.update("UPDATE data_quality_issue SET deleted = 1 WHERE quality_check_id IN (SELECT id FROM data_quality_check WHERE import_record_id = ?)", importId);
        jdbcTemplate.update("UPDATE data_quality_check SET deleted = 1 WHERE import_record_id = ?", importId);

        String checkNo = "DQ" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
        jdbcTemplate.update(
                "INSERT INTO data_quality_check (check_no, import_record_id, object_type, building_id, enterprise_id, score, grade_code, status_code, checked_at) VALUES (?, ?, ?, ?, ?, 100, 'A', 'running', CURRENT_TIMESTAMP)",
                checkNo, importId, record.get("object_type"), record.get("building_id"), record.get("enterprise_id"));
        Long checkId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        List<Issue> issues = new ArrayList<>();
        collectImportErrors(importId, issues);
        collectEnergyIssues(importId, issues);
        insertIssues(checkId == null ? 0L : checkId, issues);

        int score = calculateScore(issues);
        String grade = grade(score);
        jdbcTemplate.update("UPDATE data_quality_check SET score = ?, grade_code = ?, status_code = 'completed', checked_at = CURRENT_TIMESTAMP WHERE id = ?", score, grade, checkId);
        jdbcTemplate.update("UPDATE import_record SET status_code = 'success' WHERE id = ? AND success_rows > 0", importId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", checkId);
        result.put("checkNo", checkNo);
        result.put("importRecordId", importId);
        result.put("score", score);
        result.put("grade", grade);
        result.put("issueCount", issues.size());
        result.put("status", "已完成");
        return result;
    }

    private void collectImportErrors(long importId, List<Issue> issues) {
        List<Map<String, Object>> errors = jdbcTemplate.queryForList(
                "SELECT row_no, field_name, raw_value, error_type_code, error_message FROM import_error WHERE import_record_id = ? AND deleted = 0",
                importId);
        for (Map<String, Object> error : errors) {
            String type = string(error.get("error_type_code"), "parse_error");
            issues.add(new Issue(type, null, null, severity(type), "第" + error.get("row_no") + "行：" + error.get("error_message"), "请修正源文件字段后重新导入"));
        }
    }

    private void collectEnergyIssues(long importId, List<Issue> issues) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT e.id, e.measure_point_id, e.data_time, e.data_value, e.unit, e.energy_type_code, mp.unit AS point_unit " +
                        "FROM energy_data e JOIN measure_point mp ON mp.id = e.measure_point_id WHERE e.import_record_id = ? AND e.deleted = 0 ORDER BY e.measure_point_id, e.data_time",
                importId);
        Map<Long, EnergyRow> previousByPoint = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            Long pointId = ((Number) row.get("measure_point_id")).longValue();
            LocalDateTime time = toLocalDateTime(row.get("data_time"));
            BigDecimal value = decimal(row.get("data_value"));
            String unit = string(row.get("unit"), "");
            String pointUnit = string(row.get("point_unit"), "");
            if (value.signum() < 0) {
                issues.add(new Issue("negative_value", pointId, time, "serious", "测点数据出现负值：" + value, "核查表计倍率、采集方向或源文件录入"));
            }
            if (pointUnit.length() > 0 && unit.length() > 0 && !pointUnit.equalsIgnoreCase(unit)) {
                issues.add(new Issue("unit_mismatch", pointId, time, "medium", "导入单位 " + unit + " 与测点单位 " + pointUnit + " 不一致", "统一模板单位或修正测点配置"));
            }
            EnergyRow previous = previousByPoint.get(pointId);
            if (previous != null) {
                long hours = Duration.between(previous.time, time).toHours();
                if (hours > 1) {
                    issues.add(new Issue("continuity_gap", pointId, previous.time.plusHours(1), hours > 12 ? "serious" : "normal", "测点连续数据缺失约 " + (hours - 1) + " 小时", "补录缺失时间段数据或核查采集链路"));
                }
                if (previous.value.signum() > 0 && value.compareTo(previous.value.multiply(new BigDecimal("2.5"))) > 0) {
                    issues.add(new Issue("spike", pointId, time, "medium", "当前值较上一小时突增超过 2.5 倍", "核查是否存在异常用能、倍率错误或采集脉冲异常"));
                }
            }
            previousByPoint.put(pointId, new EnergyRow(time, value));
        }
    }

    private void insertIssues(long checkId, List<Issue> issues) {
        for (int i = 0; i < issues.size(); i++) {
            Issue issue = issues.get(i);
            jdbcTemplate.update(
                    "INSERT INTO data_quality_issue (quality_check_id, issue_code, issue_type_code, measure_point_id, data_time, severity_code, basis, suggestion, status_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'pending')",
                    checkId,
                    "DQI-" + checkId + "-" + String.format("%03d", i + 1),
                    issue.type,
                    issue.pointId,
                    issue.time == null ? null : Timestamp.valueOf(issue.time),
                    issue.severity,
                    issue.basis,
                    issue.suggestion);
        }
    }

    private int calculateScore(List<Issue> issues) {
        int score = 100;
        for (Issue issue : issues) {
            if ("serious".equals(issue.severity)) score -= 8;
            else if ("medium".equals(issue.severity)) score -= 5;
            else score -= 2;
        }
        return Math.max(score, 0);
    }

    private String grade(int score) {
        if (score >= 90) return "A";
        if (score >= 80) return "B";
        if (score >= 70) return "C";
        if (score >= 60) return "D";
        return "E";
    }

    private String severity(String type) {
        if ("point_not_found".equals(type) || "negative_value".equals(type)) return "serious";
        if ("continuity_gap".equals(type)) return "medium";
        return "medium";
    }

    private BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return BigDecimal.valueOf(((Number) value).doubleValue());
        return BigDecimal.ZERO;
    }

    private String string(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime) return (LocalDateTime) value;
        if (value instanceof Timestamp) return ((Timestamp) value).toLocalDateTime();
        return LocalDateTime.parse(String.valueOf(value).replace(' ', 'T'));
    }

    private static class EnergyRow {
        final LocalDateTime time;
        final BigDecimal value;

        EnergyRow(LocalDateTime time, BigDecimal value) {
            this.time = time;
            this.value = value;
        }
    }

    private static class Issue {
        final String type;
        final Long pointId;
        final LocalDateTime time;
        final String severity;
        final String basis;
        final String suggestion;

        Issue(String type, Long pointId, LocalDateTime time, String severity, String basis, String suggestion) {
            this.type = type;
            this.pointId = pointId;
            this.time = time;
            this.severity = severity;
            this.basis = basis;
            this.suggestion = suggestion;
        }
    }
}
