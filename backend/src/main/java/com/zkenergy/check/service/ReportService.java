package com.zkenergy.check.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ReportService {
    private final JdbcTemplate jdbcTemplate;
    private final MapService mapService;

    public ReportService(JdbcTemplate jdbcTemplate, MapService mapService) {
        this.jdbcTemplate = jdbcTemplate;
        this.mapService = mapService;
    }

    public Map<String, Object> getReport(long reportId) {
        List<Map<String, Object>> reports = mapService.list("report_record", "id").stream()
                .filter(row -> String.valueOf(reportId).equals(String.valueOf(row.get("id"))))
                .collect(Collectors.toList());
        if (reports.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "报告不存在");
        }
        return reports.get(0);
    }

    @Transactional
    public Map<String, Object> updateConclusion(long reportId, Map<String, Object> body) {
        String conclusion = String.valueOf(body.getOrDefault("conclusion", ""));
        jdbcTemplate.update("UPDATE report_record SET conclusion = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", conclusion, reportId);
        jdbcTemplate.update(
                "UPDATE report_section SET content = ?, updated_at = CURRENT_TIMESTAMP WHERE report_id = ? AND section_code = 'conclusion' AND deleted = 0",
                conclusion,
                reportId);
        if (jdbcTemplate.queryForObject("SELECT COUNT(*) FROM report_section WHERE report_id = ? AND section_code = 'conclusion' AND deleted = 0", Long.class, reportId) == 0L) {
            jdbcTemplate.update("INSERT INTO report_section (report_id, section_code, title, content, sort_order) VALUES (?, 'conclusion', '诊断结论', ?, 99)", reportId, conclusion);
        }
        return getReport(reportId);
    }

    @Transactional
    public Map<String, Object> generateForTask(long taskId) {
        Map<String, Object> task = rawTask(taskId);
        List<Long> existing = jdbcTemplate.queryForList("SELECT id FROM report_record WHERE check_task_id = ? AND deleted = 0 ORDER BY id DESC LIMIT 1", Long.class, taskId);
        long reportId = existing.isEmpty() ? createReport(task) : existing.get(0);
        refreshDetailedSections(reportId, task);
        Map<String, Object> result = resultForTaskOrEmpty(number(task.get("id")));
        jdbcTemplate.update(
                "UPDATE report_record SET conclusion = ?, generated_at = CURRENT_TIMESTAMP, status_code = 'ready', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0",
                value(result.get("summary")),
                reportId);
        jdbcTemplate.update("UPDATE check_task SET status_code = 'reported', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", taskId);
        generatePdf(reportId);
        return getReport(reportId);
    }

    public String buildReportContext(long reportId) {
        return buildReportContext(reportId, 20000);
    }

    public String buildReportContext(long reportId, int maxLength) {
        int limit = Math.max(1000, maxLength);
        Map<String, Object> report = getReport(reportId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> sections = (List<Map<String, Object>>) report.getOrDefault("sections", List.of());

        Map<String, Object> task = null;
        Map<String, Object> result = Map.of("summary", fallback(report.get("conclusion")));
        List<Map<String, Object>> alerts = List.of();
        List<Map<String, Object>> suggestions = List.of();
        Object taskId = report.get("checkTaskId");
        if (taskId != null) {
            long id = number(taskId);
            task = rawTask(id);
            result = resultForTaskOrEmpty(id);
            alerts = alertsForTask(id);
            suggestions = suggestionsForTask(id);
        }

        List<String> priorityBlocks = List.of(
                contextBlock("报告基本信息", String.join("\n",
                        "报告ID：" + fallback(report.get("id")),
                        "报告编号：" + fallback(report.get("reportNo")),
                        "报告名称：" + fallback(report.get("name")),
                        "诊断对象：" + fallback(report.get("objectName")),
                        "报告类型：" + fallback(report.get("type")),
                        "生成时间：" + fallback(report.get("createdAt")))),
                contextBlock("总体结论", String.join("\n",
                        "报告结论：" + fallback(report.get("conclusion")),
                        "诊断结论：" + fallback(result.get("summary")),
                        "数据质量：" + fallback(result.get("quality_grade_code")),
                        "综合评分：" + fallback(result.get("score")),
                        "诊断等级：" + fallback(result.get("grade_code")))),
                contextBlock("异常问题", formatAlerts(alerts)),
                contextBlock("节能建议", formatSuggestions(suggestions))
        );

        List<String> secondaryBlocks = new ArrayList<>();
        if (task != null) {
            secondaryBlocks.add(contextBlock("关联诊断任务和月度统计", String.join("\n",
                    "任务名称：" + fallback(task.get("name")),
                    "诊断周期：" + fallback(task.get("start_date")) + " 至 " + fallback(task.get("end_date")),
                    "诊断状态：" + fallback(task.get("status_code")),
                    "主要指标摘要：" + energySummary(task))));
        }
        secondaryBlocks.add(contextBlock("其他报告章节", otherSections(sections)));

        return composeContext(priorityBlocks, secondaryBlocks, limit);
    }

    public String preview(long reportId) {
        Map<String, Object> report = getReport(reportId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> sections = (List<Map<String, Object>>) report.getOrDefault("sections", List.of());
        StringBuilder html = new StringBuilder();
        html.append("<!doctype html><html><head><meta charset='utf-8'><title>")
                .append(escape(String.valueOf(report.get("name"))))
                .append("</title><style>body{font-family:Arial,'PingFang SC','Microsoft YaHei',sans-serif;color:#17325f;margin:40px;line-height:1.8}h1{text-align:center;color:#0b64d8}h2{border-bottom:1px solid #dce6f3;padding-bottom:6px}table{width:100%;border-collapse:collapse}td{border:1px solid #dce6f3;padding:8px}</style></head><body>");
        html.append("<h1>").append(escape(String.valueOf(report.get("name")))).append("</h1>");
        html.append("<table><tr><td>报告编号</td><td>").append(escape(String.valueOf(report.get("reportNo")))).append("</td><td>对象名称</td><td>")
                .append(escape(String.valueOf(report.get("objectName")))).append("</td></tr><tr><td>报告类型</td><td>")
                .append(escape(String.valueOf(report.get("type")))).append("</td><td>生成日期</td><td>")
                .append(escape(String.valueOf(report.get("createdAt")))).append("</td></tr></table>");
        for (Map<String, Object> section : sections) {
            html.append("<h2>").append(escape(String.valueOf(section.get("title")))).append("</h2><p>")
                    .append(escape(String.valueOf(section.get("content")))).append("</p>");
        }
        html.append("</body></html>");
        return html.toString();
    }

    @Transactional
    public byte[] generatePdf(long reportId) {
        Map<String, Object> report = getReport(reportId);
        List<String> lines = new ArrayList<>();
        lines.add("振坤AI能效体检系统");
        lines.add(String.valueOf(report.get("name")));
        lines.add("报告编号：" + value(report.get("reportNo")));
        lines.add("对象名称：" + value(report.get("objectName")));
        lines.add("报告类型：" + value(report.get("type")));
        lines.add("编制工程师：" + value(report.get("engineer")));
        lines.add("生成日期：" + value(report.get("createdAt")));
        lines.add(" ");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> sections = (List<Map<String, Object>>) report.getOrDefault("sections", List.of());
        for (Map<String, Object> section : sections) {
            lines.add("【" + value(section.get("title")) + "】");
            lines.addAll(wrap(value(section.get("content")), 32));
            lines.add(" ");
        }
        byte[] pdf = simplePdf(lines);
        try {
            Path dir = Path.of("target", "generated-reports");
            Files.createDirectories(dir);
            String filename = "report-" + reportId + ".pdf";
            Path file = dir.resolve(filename);
            Files.write(file, pdf);
            long fileId = saveReportFile(reportId, filename, String.valueOf(report.get("name")) + ".pdf", pdf.length, file.toString());
            jdbcTemplate.update("UPDATE report_record SET file_resource_id = ?, status_code = 'ready', updated_at = CURRENT_TIMESTAMP WHERE id = ?", fileId, reportId);
        } catch (Exception ex) {
            throw new IllegalStateException("生成PDF失败：" + ex.getMessage(), ex);
        }
        return pdf;
    }

    public byte[] pdfBytes(long reportId) {
        List<String> paths = jdbcTemplate.queryForList(
                "SELECT f.storage_path FROM report_record r JOIN file_resource f ON f.id = r.file_resource_id AND f.deleted = 0 WHERE r.id = ? AND r.deleted = 0",
                String.class,
                reportId);
        if (!paths.isEmpty()) {
            try {
                Path path = Path.of(paths.get(0));
                if (Files.exists(path)) {
                    return Files.readAllBytes(path);
                }
            } catch (Exception ignored) {
            }
        }
        return generatePdf(reportId);
    }

    private long createReport(Map<String, Object> task) {
        String objectType = String.valueOf(task.get("object_type"));
        String objectName = objectName(task);
        String type = "enterprise".equals(objectType) ? "enterprise_check" : "building_check";
        String reportNo = "RPT" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO report_record (report_no, name, type_code, check_task_id, object_type, building_id, enterprise_id, engineer_id, status_code, conclusion, generated_at) VALUES (?, ?, ?, ?, ?, ?, ?, 3, 'ready', ?, CURRENT_TIMESTAMP)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, reportNo);
            ps.setString(2, objectName + "能效诊断报告");
            ps.setString(3, type);
            ps.setLong(4, number(task.get("id")));
            ps.setString(5, objectType);
            if (task.get("building_id") == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, number(task.get("building_id")));
            if (task.get("enterprise_id") == null) ps.setNull(7, java.sql.Types.BIGINT); else ps.setLong(7, number(task.get("enterprise_id")));
            ps.setString(8, "本报告基于对象档案、能耗数据、质量检查和诊断规则形成，建议优先处理夜间基荷、用水漏损和重点设备运行问题。");
            return ps;
        }, keyHolder);
        return keyHolder.getKey() == null ? 0L : keyHolder.getKey().longValue();
    }

    private void refreshDetailedSections(long reportId, Map<String, Object> task) {
        jdbcTemplate.update("UPDATE report_section SET deleted = 1 WHERE report_id = ?", reportId);
        long taskId = number(task.get("id"));
        Map<String, Object> result = resultForTaskOrEmpty(taskId);
        String objectName = objectName(task);
        String basicInfo = String.join("\n",
                "任务名称：" + fallback(task.get("name")),
                "诊断对象：" + objectName,
                "对象类型：" + fallback(task.get("object_type")),
                "诊断周期：" + fallback(task.get("start_date")) + " 至 " + fallback(task.get("end_date")),
                "诊断时间：" + fallback(task.get("finished_at")),
                "报告编号：" + fallback(reportNo(reportId)));
        String overview = String.join("\n",
                "总体结论：" + fallback(result.get("summary")),
                "数据质量：" + fallback(result.get("quality_grade_code")),
                "综合评分：" + fallback(result.get("score")),
                "诊断等级：" + fallback(result.get("grade_code")),
                "主要指标摘要：" + energySummary(task));
        List<String[]> sections = List.of(
                new String[]{"basic", "基本信息", basicInfo},
                new String[]{"overview", "诊断结果概览", overview},
                new String[]{"alerts", "异常问题", formatAlerts(alertsForTask(taskId))},
                new String[]{"projects", "节能建议", formatSuggestions(suggestionsForTask(taskId))},
                new String[]{"conclusion", "诊断结论", fallback(result.get("summary"))}
        );
        int sort = 1;
        for (String[] section : sections) {
            jdbcTemplate.update("INSERT INTO report_section (report_id, section_code, title, content, sort_order) VALUES (?, ?, ?, ?, ?)",
                    reportId, section[0], section[1], section[2], sort++);
        }
    }

    private Map<String, Object> resultForTaskOrEmpty(long taskId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT * FROM check_result WHERE check_task_id = ? AND deleted = 0 ORDER BY id DESC LIMIT 1", taskId);
        return rows.isEmpty() ? Map.of("summary", "暂无相关数据") : rows.get(0);
    }

    private List<Map<String, Object>> alertsForTask(long taskId) {
        return jdbcTemplate.queryForList(
                "SELECT a.alert_no, COALESCE(r.name, r.code, a.alert_type_code) AS alert_name, a.severity_code, a.basis, a.suggestion, h.hit_value, h.threshold_value " +
                        "FROM diagnosis_alert a LEFT JOIN diagnosis_rule r ON r.id = a.rule_id AND r.deleted = 0 " +
                        "LEFT JOIN check_rule_hit h ON h.check_task_id = a.check_task_id AND h.rule_id = a.rule_id AND h.deleted = 0 " +
                        "WHERE a.check_task_id = ? AND a.deleted = 0 ORDER BY a.id",
                taskId);
    }

    private List<Map<String, Object>> suggestionsForTask(long taskId) {
        return jdbcTemplate.queryForList(
                "SELECT name, project_type_code, measure_code, priority_code, estimated_saving, estimated_saving_unit, estimated_rate, payback_period, saving_potential_code, investment_level_code " +
                        "FROM project_suggestion WHERE check_task_id = ? AND deleted = 0 ORDER BY id",
                taskId);
    }

    private String energySummary(Map<String, Object> task) {
        String objectType = value(task.get("object_type"));
        String idColumn = "enterprise".equals(objectType) ? "enterprise_id" : "building_id";
        Object objectId = "enterprise".equals(objectType) ? task.get("enterprise_id") : task.get("building_id");
        if (objectId == null) {
            return "暂无相关数据";
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT COUNT(*) AS row_count, COALESCE(SUM(electricity),0) AS electricity, COALESCE(SUM(water),0) AS water, COALESCE(SUM(gas),0) AS gas, COALESCE(SUM(carbon),0) AS carbon, COALESCE(SUM(energy_cost),0) AS energy_cost " +
                        "FROM energy_monthly_stat WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? AND stat_month BETWEEN ? AND ?",
                objectType,
                objectId,
                monthValue(task.get("start_date")),
                monthValue(task.get("end_date")));
        if (rows.isEmpty() || numberValue(rows.get(0).get("row_count")) == 0L) {
            return "暂无相关数据";
        }
        Map<String, Object> row = rows.get(0);
        return "用电量：" + value(row.get("electricity")) + " kWh；用水量：" + value(row.get("water")) +
                " m3；用气量：" + value(row.get("gas")) + "；碳排放：" + value(row.get("carbon")) +
                "；能源费用：" + value(row.get("energy_cost"));
    }

    private String formatAlerts(List<Map<String, Object>> alerts) {
        if (alerts.isEmpty()) {
            return "暂无相关数据";
        }
        List<String> lines = new ArrayList<>();
        int index = 1;
        for (Map<String, Object> alert : alerts) {
            lines.add(index++ + ". 异常名称：" + fallback(alert.get("alert_name")) +
                    "；异常等级：" + fallback(alert.get("severity_code")) +
                    "；异常描述：" + fallback(alert.get("basis")) +
                    "；相关数值：" + valueWithThreshold(alert.get("hit_value"), alert.get("threshold_value")) +
                    "；建议：" + fallback(alert.get("suggestion")));
        }
        return String.join("\n", lines);
    }

    private String formatSuggestions(List<Map<String, Object>> suggestions) {
        if (suggestions.isEmpty()) {
            return "暂无相关数据";
        }
        List<String> lines = new ArrayList<>();
        int index = 1;
        for (Map<String, Object> suggestion : suggestions) {
            lines.add(index++ + ". 建议名称：" + fallback(suggestion.get("name")) +
                    "；建议内容：" + fallback(suggestion.get("measure_code")) +
                    "；优先级：" + fallback(suggestion.get("priority_code")) +
                    "；预计节能量：" + savingText(suggestion) +
                    "；预计收益/投资回收：" + paybackText(suggestion));
        }
        return String.join("\n", lines);
    }

    private void appendRows(StringBuilder builder, String title, List<Map<String, Object>> rows) {
        appendLine(builder, "");
        appendLine(builder, title);
        if (rows.isEmpty()) {
            appendLine(builder, "暂无相关数据");
            return;
        }
        for (Map<String, Object> row : rows) {
            appendLine(builder, row.entrySet().stream()
                    .map(entry -> entry.getKey() + "：" + value(entry.getValue()))
                    .collect(Collectors.joining("；")));
        }
    }

    private String contextBlock(String title, String content) {
        return title + "\n" + fallback(content);
    }

    private String otherSections(List<Map<String, Object>> sections) {
        List<String> rows = new ArrayList<>();
        for (Map<String, Object> section : sections) {
            if (isPrioritySection(section)) {
                continue;
            }
            rows.add("章节：" + fallback(section.get("title")) + "\n" + fallback(section.get("content")));
        }
        return rows.isEmpty() ? "暂无相关数据" : String.join("\n\n", rows);
    }

    private boolean isPrioritySection(Map<String, Object> section) {
        String code = firstText(section.get("sectionCode"), section.get("section_code"), section.get("code"));
        String title = value(section.get("title"));
        return List.of("basic", "overview", "alerts", "projects", "conclusion").contains(code)
                || List.of("基本信息", "诊断结果概览", "异常问题", "节能建议", "诊断结论").contains(title);
    }

    private String composeContext(List<String> priorityBlocks, List<String> secondaryBlocks, int maxLength) {
        StringBuilder builder = new StringBuilder();
        int priorityBudget = Math.max(800, maxLength * 80 / 100);
        priorityBudget = Math.min(priorityBudget, maxLength);
        int[] weights = {2, 2, 3, 3};
        for (int i = 0; i < priorityBlocks.size(); i++) {
            int blockLimit = Math.max(80, priorityBudget * weights[Math.min(i, weights.length - 1)] / 10);
            appendContextBlock(builder, priorityBlocks.get(i), blockLimit, maxLength);
        }
        for (String block : secondaryBlocks) {
            int remaining = maxLength - builder.length();
            if (remaining <= 0) {
                appendOmittedNotice(builder, maxLength);
                break;
            }
            appendContextBlock(builder, block, remaining, maxLength);
        }
        return builder.toString().trim();
    }

    private void appendContextBlock(StringBuilder builder, String block, int blockLimit, int maxLength) {
        String prefix = builder.length() == 0 ? "" : "\n\n";
        int available = maxLength - builder.length() - prefix.length();
        if (available <= 0) {
            return;
        }
        int limit = Math.max(1, Math.min(blockLimit, available));
        builder.append(prefix).append(limitWithNotice(block, limit));
    }

    private String limitWithNotice(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        String notice = "\n[部分次要内容因长度限制已省略]";
        if (maxLength <= notice.length() + 1) {
            return safeSubstring(text, maxLength);
        }
        return safeSubstring(text, maxLength - notice.length()) + notice;
    }

    private void appendOmittedNotice(StringBuilder builder, int maxLength) {
        String notice = "\n\n[部分次要内容因长度限制已省略]";
        if (builder.length() + notice.length() <= maxLength) {
            builder.append(notice);
        }
    }

    private String safeSubstring(String text, int maxLength) {
        int end = Math.min(Math.max(maxLength, 0), text.length());
        if (end > 0 && Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(0, end);
    }

    private String firstText(Object... values) {
        for (Object current : values) {
            String text = value(current);
            if (StringUtils.hasText(text)) {
                return text;
            }
        }
        return "";
    }

    private void appendLine(StringBuilder builder, String line) {
        builder.append(line).append('\n');
    }

    private String reportNo(long reportId) {
        List<String> rows = jdbcTemplate.queryForList("SELECT report_no FROM report_record WHERE id = ? AND deleted = 0", String.class, reportId);
        return rows.isEmpty() ? "" : rows.get(0);
    }

    private String monthValue(Object value) {
        String text = value(value);
        return text.length() >= 7 ? text.substring(0, 7) : text;
    }

    private long numberValue(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (!StringUtils.hasText(value(value))) {
            return 0L;
        }
        return Long.parseLong(value(value));
    }

    private String fallback(Object value) {
        String text = value(value);
        return StringUtils.hasText(text) ? text : "暂无相关数据";
    }

    private String valueWithThreshold(Object value, Object threshold) {
        if (!StringUtils.hasText(value(value))) {
            return "暂无相关数据";
        }
        if (!StringUtils.hasText(value(threshold))) {
            return value(value);
        }
        return value(value) + "，阈值：" + value(threshold);
    }

    private String savingText(Map<String, Object> suggestion) {
        if (!StringUtils.hasText(value(suggestion.get("estimated_saving")))) {
            return "暂无相关数据";
        }
        return value(suggestion.get("estimated_saving")) + " " + value(suggestion.get("estimated_saving_unit"));
    }

    private String paybackText(Map<String, Object> suggestion) {
        List<String> parts = new ArrayList<>();
        if (StringUtils.hasText(value(suggestion.get("estimated_rate")))) {
            parts.add("节能率：" + value(suggestion.get("estimated_rate")) + "%");
        }
        if (StringUtils.hasText(value(suggestion.get("payback_period")))) {
            parts.add("回收期：" + value(suggestion.get("payback_period")) + "年");
        }
        return parts.isEmpty() ? "暂无相关数据" : String.join("；", parts);
    }

    private Map<String, Object> rawTask(long taskId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT * FROM check_task WHERE id = ? AND deleted = 0", taskId);
        if (rows.isEmpty()) throw new IllegalArgumentException("体检任务不存在");
        return rows.get(0);
    }

    private String objectName(Map<String, Object> task) {
        String table = "enterprise".equals(String.valueOf(task.get("object_type"))) ? "enterprise" : "building";
        Object id = "enterprise".equals(String.valueOf(task.get("object_type"))) ? task.get("enterprise_id") : task.get("building_id");
        if (id == null) return "综合对象";
        List<String> names = jdbcTemplate.queryForList("SELECT name FROM " + table + " WHERE id = ? AND deleted = 0", String.class, id);
        return names.isEmpty() ? "综合对象" : names.get(0);
    }

    private long saveReportFile(long reportId, String filename, String originalName, long size, String path) {
        List<Long> fileIds = jdbcTemplate.queryForList(
                "SELECT file_resource_id FROM report_record WHERE id = ? AND deleted = 0 AND file_resource_id IS NOT NULL",
                Long.class,
                reportId);
        if (!fileIds.isEmpty()) {
            long fileId = fileIds.get(0);
            Long validCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM file_resource WHERE id = ? AND deleted = 0", Long.class, fileId);
            Long sharedCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM report_record WHERE file_resource_id = ? AND id <> ? AND deleted = 0", Long.class, fileId, reportId);
            if (validCount != null && validCount > 0 && (sharedCount == null || sharedCount == 0)) {
                updateFile(fileId, filename, originalName, size, path);
                return fileId;
            }
        }
        return insertFile(filename, originalName, size, path);
    }

    private void updateFile(long fileId, String filename, String originalName, long size, String path) {
        jdbcTemplate.update(
                "UPDATE file_resource SET file_name = ?, original_name = ?, file_type = 'pdf', file_size = ?, storage_path = ?, business_type_code = 'report', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0",
                filename,
                originalName,
                size,
                path,
                fileId);
    }

    private long insertFile(String filename, String originalName, long size, String path) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO file_resource (file_name, original_name, file_type, file_size, storage_path, business_type_code, uploader_id) VALUES (?, ?, 'pdf', ?, ?, 'report', 3)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, filename);
            ps.setString(2, originalName);
            ps.setLong(3, size);
            ps.setString(4, path);
            return ps;
        }, keyHolder);
        return keyHolder.getKey() == null ? 0L : keyHolder.getKey().longValue();
    }

    private byte[] simplePdf(List<String> lines) {
        try {
            ByteArrayOutputStream content = new ByteArrayOutputStream();
            content.write("BT\n/F1 18 Tf\n60 790 Td\n".getBytes(StandardCharsets.ISO_8859_1));
            int index = 0;
            for (String line : lines) {
                int size = index < 2 ? (index == 0 ? 20 : 16) : 11;
                content.write(("/F1 " + size + " Tf\n").getBytes(StandardCharsets.ISO_8859_1));
                content.write(("<" + hex(line) + "> Tj\n0 -" + (index < 2 ? 28 : 18) + " Td\n").getBytes(StandardCharsets.ISO_8859_1));
                index++;
                if (index > 38) break;
            }
            content.write("ET\n".getBytes(StandardCharsets.ISO_8859_1));
            byte[] stream = content.toByteArray();
            List<byte[]> objects = new ArrayList<>();
            objects.add("<< /Type /Catalog /Pages 2 0 R >>".getBytes(StandardCharsets.ISO_8859_1));
            objects.add("<< /Type /Pages /Kids [3 0 R] /Count 1 >>".getBytes(StandardCharsets.ISO_8859_1));
            objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 7 0 R >>".getBytes(StandardCharsets.ISO_8859_1));
            objects.add("<< /Type /Font /Subtype /Type0 /BaseFont /STSong-Light /Encoding /UniGB-UCS2-H /DescendantFonts [5 0 R] >>".getBytes(StandardCharsets.ISO_8859_1));
            objects.add("<< /Type /Font /Subtype /CIDFontType0 /BaseFont /STSong-Light /CIDSystemInfo << /Registry (Adobe) /Ordering (GB1) /Supplement 2 >> /FontDescriptor 6 0 R >>".getBytes(StandardCharsets.ISO_8859_1));
            objects.add("<< /Type /FontDescriptor /FontName /STSong-Light /Flags 6 /FontBBox [0 -120 1000 880] /ItalicAngle 0 /Ascent 880 /Descent -120 /CapHeight 880 /StemV 80 >>".getBytes(StandardCharsets.ISO_8859_1));
            objects.add(("<< /Length " + stream.length + " >>\nstream\n" + new String(stream, StandardCharsets.ISO_8859_1) + "endstream").getBytes(StandardCharsets.ISO_8859_1));
            ByteArrayOutputStream pdf = new ByteArrayOutputStream();
            pdf.write("%PDF-1.4\n".getBytes(StandardCharsets.ISO_8859_1));
            List<Integer> offsets = new ArrayList<>();
            for (int i = 0; i < objects.size(); i++) {
                offsets.add(pdf.size());
                pdf.write(((i + 1) + " 0 obj\n").getBytes(StandardCharsets.ISO_8859_1));
                pdf.write(objects.get(i));
                pdf.write("\nendobj\n".getBytes(StandardCharsets.ISO_8859_1));
            }
            int xref = pdf.size();
            pdf.write(("xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n").getBytes(StandardCharsets.ISO_8859_1));
            for (Integer offset : offsets) {
                pdf.write(String.format("%010d 00000 n \n", offset).getBytes(StandardCharsets.ISO_8859_1));
            }
            pdf.write(("trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF").getBytes(StandardCharsets.ISO_8859_1));
            return pdf.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("生成PDF内容失败", ex);
        }
    }

    private String hex(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_16BE);
        StringBuilder builder = new StringBuilder();
        for (byte b : bytes) {
            builder.append(String.format("%02X", b));
        }
        return builder.toString();
    }

    private List<String> wrap(String text, int size) {
        List<String> rows = new ArrayList<>();
        if (!StringUtils.hasText(text)) return rows;
        for (int i = 0; i < text.length(); i += size) {
            rows.add(text.substring(i, Math.min(i + size, text.length())));
        }
        return rows;
    }

    private String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String value(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private long number(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : Long.parseLong(String.valueOf(value));
    }
}
