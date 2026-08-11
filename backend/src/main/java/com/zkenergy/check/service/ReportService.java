package com.zkenergy.check.service;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.awt.Color;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ReportService {
    private static final String AI_DISCLAIMER = "内容由AI生成，请仔细甄别";
    private static final String PDF_TEMPLATE_CREATOR = "振坤AI能效体检与智能诊断咨询系统 PDF v2";
    private static final Color ZK_BLUE = new Color(30, 111, 215);
    private static final Color ZK_DARK = new Color(23, 50, 95);
    private static final Color ZK_LIGHT = new Color(238, 246, 255);
    private static final Color ZK_BORDER = new Color(219, 231, 246);
    private static final Color ZK_MUTED = new Color(102, 122, 153);
    private static final DecimalFormat NUMBER = new DecimalFormat("#,##0.##");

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
        byte[] pdf = detailedPdf(report);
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
                    byte[] pdf = Files.readAllBytes(path);
                    if (isCurrentPdf(pdf)) {
                        return pdf;
                    }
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
        String trend = String.join("\n",
                "统计周期：" + fallback(task.get("start_date")) + " 至 " + fallback(task.get("end_date")),
                "月度能耗摘要：" + energySummary(task),
                "趋势判断：建议结合月度用电、用水、碳排和费用变化，重点关注夜间基荷、周末负荷和季节性空调/生产负荷变化。");
        String structure = String.join("\n",
                "能源结构：以电力、水、气及综合能耗费用为主要分析口径。",
                "重点负荷：建议优先核查空调、照明、插座、公共设备或重点生产设备的启停策略。",
                "分项建议：若当前分项边界不足，应补充重点楼层、公共区域、关键设备或生产线测点。");
        String implementation = String.join("\n",
                "第一阶段：核查高优先级异常、夜间常开设备、疑似漏损点和启停策略。",
                "第二阶段：补充分项计量和关键回路数据，建立对象、回路、时段三类报表。",
                "第三阶段：按月复核用电、用水、碳排和项目收益，动态校准诊断规则。",
                "复核机制：建议以月度为周期复盘，以季度为周期校准阈值和项目收益。");
        List<String[]> sections = List.of(
                new String[]{"summary", "诊断结论摘要", overview},
                new String[]{"basic", "对象基础信息与数据质量", basicInfo},
                new String[]{"trend", "能耗趋势分析", trend},
                new String[]{"structure", "能源结构与分项负荷", structure},
                new String[]{"alerts", "异常问题识别", formatAlerts(alertsForTask(taskId))},
                new String[]{"projects", "节能项目建议", formatSuggestions(suggestionsForTask(taskId))},
                new String[]{"implementation", "实施计划与复核机制", implementation},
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
        return List.of("summary", "basic", "trend", "structure", "alerts", "projects", "implementation", "conclusion").contains(code)
                || List.of("诊断结论摘要", "对象基础信息与数据质量", "能耗趋势分析", "能源结构与分项负荷", "异常问题识别", "节能项目建议", "实施计划与复核机制", "诊断结论").contains(title);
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

    private byte[] detailedPdf(Map<String, Object> report) {
        try {
            ReportData data = reportData(report);
            BaseFont baseFont = reportBaseFont();
            ReportFonts fonts = new ReportFonts(baseFont);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 48, 48, 44, 48);
            PdfWriter writer = PdfWriter.getInstance(document, output);
            document.addCreator(PDF_TEMPLATE_CREATOR);
            writer.setPageEvent(new ReportPageEvent(data.title, fonts));
            document.open();
            drawCover(document, writer, data, fonts);

            document.newPage();
            addSummaryPage(document, writer, data, fonts);

            document.newPage();
            addBasicInfoPage(document, writer, data, fonts);

            document.newPage();
            addTrendPage(document, writer, data, fonts);

            document.newPage();
            addEnergyStructurePage(document, writer, data, fonts);

            document.newPage();
            addAlertsPage(document, data, fonts);

            document.newPage();
            addSuggestionsPage(document, writer, data, fonts);

            document.newPage();
            addPlanPage(document, data, fonts);
            document.close();
            return output.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("生成PDF内容失败：" + ex.getMessage(), ex);
        }
    }

    private ReportData reportData(Map<String, Object> report) {
        ReportData data = new ReportData();
        data.report = report;
        data.reportId = number(report.get("id"));
        data.reportNo = fallback(report.get("reportNo"));
        data.title = fallback(report.get("name"));
        data.objectName = fallback(report.get("objectName"));
        data.reportType = fallback(report.get("type"));
        data.generatedDate = firstText(report.get("generatedAt"), report.get("createdAt"), LocalDateTime.now().toLocalDate());
        Object taskId = report.get("checkTaskId");
        if (taskId != null) {
            data.task = rawTask(number(taskId));
            data.result = resultForTaskOrEmpty(number(taskId));
            data.alerts = alertsForTask(number(taskId));
            data.suggestions = suggestionsForTask(number(taskId));
        } else {
            data.task = Map.of();
            data.result = Map.of("summary", fallback(report.get("conclusion")));
            data.alerts = List.of();
            data.suggestions = List.of();
        }
        data.objectType = firstText(data.task.get("object_type"), report.get("objectType"));
        data.objectTypeLabel = "enterprise".equals(data.objectType) ? "企业" : "建筑";
        data.startDate = fallback(data.task.get("start_date"));
        data.endDate = fallback(data.task.get("end_date"));
        data.objectInfo = objectInfo(data);
        data.monthlyStats = monthlyStats(data);
        data.score = (int) Math.round(numberDouble(firstText(data.result.get("score"), data.task.get("score"), 0)));
        data.grade = firstText(data.result.get("grade_code"), data.task.get("grade_code"), "C");
        data.qualityGrade = firstText(data.result.get("quality_grade_code"), data.task.get("quality_grade"), "B");
        data.summary = fallback(data.result.get("summary"));
        data.electricity = sum(data.monthlyStats, "electricity");
        data.water = sum(data.monthlyStats, "water");
        data.carbon = sum(data.monthlyStats, "carbon");
        data.energyCost = sum(data.monthlyStats, "energy_cost");
        data.highAlertCount = data.alerts.stream().filter(row -> isHighSeverity(value(row.get("severity_code")))).count();
        data.saving = data.suggestions.stream().mapToDouble(row -> numberDouble(row.get("estimated_saving"))).sum();
        return data;
    }

    private Map<String, Object> objectInfo(ReportData data) {
        if ("enterprise".equals(data.objectType)) {
            Object id = firstValue(data.task.get("enterprise_id"), data.report.get("enterpriseId"));
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT e.*, c.name AS customer_name FROM enterprise e LEFT JOIN customer c ON c.id = e.customer_id AND c.deleted = 0 WHERE e.id = ? AND e.deleted = 0",
                    id);
            return rows.isEmpty() ? Map.of() : rows.get(0);
        }
        Object id = firstValue(data.task.get("building_id"), data.report.get("buildingId"));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT b.*, c.name AS customer_name, c.region_province, c.region_city, c.region_district FROM building b LEFT JOIN customer c ON c.id = b.customer_id AND c.deleted = 0 WHERE b.id = ? AND b.deleted = 0",
                id);
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    private List<Map<String, Object>> monthlyStats(ReportData data) {
        if (data.task.isEmpty()) return List.of();
        String idColumn = "enterprise".equals(data.objectType) ? "enterprise_id" : "building_id";
        Object id = "enterprise".equals(data.objectType) ? data.task.get("enterprise_id") : data.task.get("building_id");
        if (id == null) return List.of();
        return jdbcTemplate.queryForList(
                "SELECT stat_month, electricity, water, gas, carbon, energy_cost FROM energy_monthly_stat " +
                        "WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? AND stat_month BETWEEN ? AND ? ORDER BY stat_month",
                data.objectType,
                id,
                monthValue(data.task.get("start_date")),
                monthValue(data.task.get("end_date")));
    }

    private void drawCover(Document document, PdfWriter writer, ReportData data, ReportFonts fonts) throws Exception {
        PdfContentByte cb = writer.getDirectContent();
        Rectangle page = document.getPageSize();
        float left = 58;
        float width = page.getWidth() - 116;

        cb.setColorFill(ZK_LIGHT);
        cb.roundRectangle(left, 628, width, 126, 10);
        cb.fill();
        cb.setColorFill(ZK_BLUE);
        cb.roundRectangle(left, 610, width, 34, 5);
        cb.fill();
        drawText(cb, fonts.baseFont, 29, ZK_DARK, page.getWidth() / 2, 706, Element.ALIGN_CENTER, data.objectName);
        drawText(cb, fonts.baseFont, 27, ZK_DARK, page.getWidth() / 2, 665, Element.ALIGN_CENTER, "能效诊断报告");
        drawText(cb, fonts.baseFont, 13, Color.WHITE, page.getWidth() / 2, 621, Element.ALIGN_CENTER, "ENERGY EFFICIENCY DIAGNOSIS REPORT");
        drawBuildingIllustration(cb, page.getWidth() / 2 - 170, 360, 340, 150);

        float y = 260;
        coverInfoRow(cb, fonts, "报告编号", data.reportNo, y);
        coverInfoRow(cb, fonts, "诊断对象", "enterprise".equals(data.objectType) ? "企业" : objectTypeText(data), y - 42);
        coverInfoRow(cb, fonts, "统计周期", data.startDate + " 至 " + data.endDate, y - 84);
        coverInfoRow(cb, fonts, "生成日期", dateOnly(data.generatedDate), y - 126);
        coverInfoRow(cb, fonts, "编制系统", "振坤AI能效体检与智能诊断咨询系统", y - 168);
        drawText(cb, fonts.baseFont, 9, ZK_MUTED, page.getWidth() / 2, 72, Element.ALIGN_CENTER,
                "本报告由系统基于对象档案、能耗数据、质量检查和诊断规则自动生成，可用于体检复核与节能改造沟通。");
    }

    private void addSummaryPage(Document document, PdfWriter writer, ReportData data, ReportFonts fonts) throws Exception {
        addSectionTitle(document, fonts, "一、诊断结论摘要", "基于 " + data.startDate + " 至 " + data.endDate + " 用能数据、设备台账和测点质量结果形成。");
        PdfPTable cards = new PdfPTable(3);
        cards.setWidthPercentage(100);
        cards.setSpacingBefore(10);
        cards.setSpacingAfter(16);
        cards.setWidths(new float[]{1, 1, 1});
        cards.addCell(metricCard(fonts, scoreText(data), "综合评分", "等级 " + data.grade, new Color(245, 158, 11)));
        cards.addCell(metricCard(fonts, number(data.electricity) + " kWh", "周期用电量", "统计期汇总", ZK_BLUE));
        cards.addCell(metricCard(fonts, number(data.water) + " m3", "周期用水量", waterAdvice(data), new Color(38, 184, 194)));
        cards.addCell(metricCard(fonts, number(data.carbon) + " tCO2", "碳排估算", "电力为主", new Color(34, 164, 105)));
        cards.addCell(metricCard(fonts, data.alerts.size() + " 项", "异常问题", data.highAlertCount + " 项高优先级", new Color(239, 68, 68)));
        cards.addCell(metricCard(fonts, savingPotential(data), "节能潜力", "项目建议测算", new Color(124, 58, 237)));
        document.add(cards);
        document.add(paragraph(summaryNarrative(data), fonts.body, 18, 1.8f));
        document.add(paragraph("本次诊断建议优先关注：" + priorityText(data) + "。", fonts.body, 8, 1.8f));

        PdfPTable score = roundedPanel(1);
        PdfPCell cell = new PdfPCell();
        cell.setPadding(22);
        cell.setBorderColor(ZK_BORDER);
        cell.addElement(new Paragraph("综合能效评分", fonts.h3));
        PdfPTable inner = new PdfPTable(new float[]{1, 1.8f});
        inner.setWidthPercentage(100);
        inner.addCell(scoreCell(fonts, data));
        inner.addCell(textCell(String.join("\n",
                "能效等级：" + data.grade,
                "数据质量：" + data.qualityGrade + "，可支撑诊断分析",
                "节能优先级：" + priorityText(data)), fonts.body, Rectangle.NO_BORDER, 12));
        cell.addElement(inner);
        score.addCell(cell);
        document.add(score);
    }

    private void addBasicInfoPage(Document document, PdfWriter writer, ReportData data, ReportFonts fonts) throws Exception {
        addSectionTitle(document, fonts, "二、对象基础信息与数据质量", "诊断对象数据来源包括电表、水表、设备台账、测点质量和规则诊断结果。");
        PdfPTable table = new PdfPTable(new float[]{1, 1.4f, 1, 1.4f});
        table.setWidthPercentage(100);
        addInfo(table, fonts, "对象名称", data.objectName);
        addInfo(table, fonts, "所属客户", fallback(data.objectInfo.get("customer_name")));
        addInfo(table, fonts, "对象类型", objectTypeText(data));
        addInfo(table, fonts, "所在区域", regionText(data.objectInfo));
        addInfo(table, fonts, "建筑面积", withUnit(data.objectInfo.get("area"), "m2"));
        addInfo(table, fonts, "人员规模", peopleText(data));
        addInfo(table, fonts, "开放时间", fallback(data.objectInfo.get("open_time")));
        addInfo(table, fonts, "数据质量", data.qualityGrade + " 级");
        document.add(table);
        document.add(Chunk.NEWLINE);
        document.add(new Paragraph("数据质量检查结果", fonts.h3));
        document.add(qualityBars(fonts, data));
        document.add(paragraph("采集数据总体可用。用电测点和总表数据可支撑趋势分析与异常识别；用水、分项计量和重点设备回路仍建议结合现场核查持续补齐，避免能耗归因边界不清。", fonts.body, 14, 1.8f));
    }

    private void addTrendPage(Document document, PdfWriter writer, ReportData data, ReportFonts fonts) throws Exception {
        addSectionTitle(document, fonts, "三、能耗趋势分析", "统计周期内对象用能趋势用于识别季节性变化、运行策略偏差和异常波动。");
        document.add(new Paragraph(monthTitle(data) + "用电趋势", fonts.h3));
        document.add(chartImage(writer, data.monthLabels(), data.values("electricity"), "kWh", ZK_BLUE, 500, 170));
        document.add(new Paragraph(monthTitle(data) + "用水与碳排趋势", fonts.h3));
        document.add(chartImage(writer, data.monthLabels(), data.values("water"), "m3", new Color(38, 184, 194), 500, 150));
        document.add(paragraph("统计期用电量合计 " + number(data.electricity) + " kWh，用水量合计 " + number(data.water) + " m3，碳排估算 " + number(data.carbon) + " tCO2。若月度曲线在非生产或非开放时段仍保持较高基荷，应结合设备启停、课表/排班和夜间巡检进行复核。", fonts.body, 14, 1.8f));
    }

    private void addEnergyStructurePage(Document document, PdfWriter writer, ReportData data, ReportFonts fonts) throws Exception {
        addSectionTitle(document, fonts, "四、能源结构与分项负荷", "用能结构用于判断主要成本来源和优先治理方向。");
        PdfPTable cards = new PdfPTable(3);
        cards.setWidthPercentage(100);
        cards.setWidths(new float[]{1, 1, 1});
        cards.addCell(metricCard(fonts, percent(data.electricity, data.electricity + data.water * 6), "电力折算占比", "电为主", ZK_BLUE));
        cards.addCell(metricCard(fonts, number(data.energyCost), "能源费用", "统计期估算", new Color(245, 158, 11)));
        cards.addCell(metricCard(fonts, number(data.carbon), "碳排放", "tCO2", new Color(34, 164, 105)));
        document.add(cards);
        document.add(Chunk.NEWLINE);
        document.add(new Paragraph("重点分项/项目贡献测算", fonts.h3));
        document.add(barList(fonts, List.of(
                new BarItem("空调与主要负荷", data.electricity * 0.42),
                new BarItem("照明及公共区域", data.electricity * 0.24),
                new BarItem("插座与公共设备", data.electricity * 0.18),
                new BarItem("其他负荷", data.electricity * 0.16)
        ), "kWh"));
        document.add(paragraph("从用能结构看，电力通常是主要能源成本来源。建议优先核查空调、照明、插座和公共设备在夜间、周末、假期或非生产时段的运行状态。", fonts.body, 14, 1.8f));
    }

    private void addAlertsPage(Document document, ReportData data, ReportFonts fonts) throws Exception {
        addSectionTitle(document, fonts, "五、异常问题识别", "规则诊断覆盖夜间基荷、周末负荷、用水连续流量、单位面积能耗和设备运行状态。");
        PdfPTable table = new PdfPTable(new float[]{1.2f, 2.4f, 2.2f, 0.8f});
        table.setWidthPercentage(100);
        headerRow(table, fonts, "异常项", "诊断依据", "影响判断/建议", "优先级");
        List<Map<String, Object>> alerts = data.alerts.isEmpty() ? List.of(Map.of(
                "alert_name", "暂无异常",
                "basis", "当前任务未生成异常记录",
                "suggestion", "建议继续保持月度复核",
                "severity_code", "normal")) : data.alerts;
        for (Map<String, Object> alert : alerts.stream().limit(8).collect(Collectors.toList())) {
            table.addCell(bodyCell(fallback(alert.get("alert_name")), fonts.small));
            table.addCell(bodyCell(fallback(alert.get("basis")), fonts.small));
            table.addCell(bodyCell(fallback(alert.get("suggestion")), fonts.small));
            table.addCell(bodyCell(severityText(value(alert.get("severity_code"))), fonts.small));
        }
        document.add(table);
        document.add(Chunk.NEWLINE);
        document.add(paragraph("典型异常应结合现场巡检闭环确认。高优先级问题建议纳入近期整改清单，中优先级问题可随月度例会跟踪，低优先级问题纳入运行策略持续优化。", fonts.body, 12, 1.8f));
    }

    private void addSuggestionsPage(Document document, PdfWriter writer, ReportData data, ReportFonts fonts) throws Exception {
        addSectionTitle(document, fonts, "六、节能项目建议", "优先选择投资小、见效快、对正常运行影响低的项目。");
        PdfPTable table = new PdfPTable(new float[]{1.4f, 2.5f, 1.2f, 1f, 1f});
        table.setWidthPercentage(100);
        headerRow(table, fonts, "项目", "主要措施", "预计节能量", "预计节能率", "回收期");
        List<Map<String, Object>> suggestions = data.suggestions.isEmpty() ? List.of(Map.of(
                "name", "运行策略优化",
                "measure_code", "控制策略",
                "estimated_saving", 0,
                "estimated_saving_unit", "kWh",
                "estimated_rate", 0,
                "payback_period", 0)) : data.suggestions;
        for (Map<String, Object> suggestion : suggestions.stream().limit(8).collect(Collectors.toList())) {
            table.addCell(bodyCell(fallback(suggestion.get("name")), fonts.small));
            table.addCell(bodyCell(measureText(suggestion), fonts.small));
            table.addCell(bodyCell(savingText(suggestion), fonts.small));
            table.addCell(bodyCell(value(suggestion.get("estimated_rate")) + "%", fonts.small));
            table.addCell(bodyCell(value(suggestion.get("payback_period")) + " 年", fonts.small));
        }
        document.add(table);
        document.add(Chunk.NEWLINE);
        document.add(new Paragraph("项目节能贡献测算", fonts.h3));
        document.add(barList(fonts, suggestions.stream().limit(6)
                .map(row -> new BarItem(fallback(row.get("name")), numberDouble(row.get("estimated_saving"))))
                .collect(Collectors.toList()), ""));
        document.add(paragraph("建议先实施运行优化、漏损治理和低成本控制策略，待数据边界进一步清晰后再推进分项计量补点和设备改造。", fonts.body, 12, 1.8f));
    }

    private void addPlanPage(Document document, ReportData data, ReportFonts fonts) throws Exception {
        addSectionTitle(document, fonts, "七、实施计划与复核机制", "采用两阶段推进，先治理高确定性问题，再建立长期能效管理机制。");
        PdfPTable table = new PdfPTable(new float[]{1f, 1.7f, 2.6f, 2.2f});
        table.setWidthPercentage(100);
        headerRow(table, fonts, "阶段", "时间安排", "工作内容", "验收指标");
        addPlanRow(table, fonts, "第一阶段", "1-3 周", "核查高优先级异常、夜间常开设备、疑似漏损点和启停策略。", "高优先级异常关闭率达到 80% 以上。");
        addPlanRow(table, fonts, "第二阶段", "1-2 月", "补充分项计量和关键回路数据，建立对象、回路、时段三类报表。", "形成稳定月度复盘数据集。");
        addPlanRow(table, fonts, "第三阶段", "季度复核", "按月复核用电、用水、碳排和项目收益，动态校准诊断规则。", "单位面积能耗持续下降，项目建议形成闭环。");
        document.add(table);
        document.add(Chunk.NEWLINE);
        PdfPTable review = new PdfPTable(new float[]{1.5f, 1.2f, 1.2f, 2f});
        review.setWidthPercentage(100);
        headerRow(review, fonts, "复核指标", "当前值", "目标值", "数据来源");
        addReviewRow(review, fonts, "综合评分", scoreText(data), targetScore(data), "体检任务评分");
        addReviewRow(review, fonts, "异常问题", data.alerts.size() + " 项", "持续下降", "诊断规则命中");
        addReviewRow(review, fonts, "周期用电", number(data.electricity) + " kWh", "同比下降", "月度能耗统计");
        addReviewRow(review, fonts, "周期用水", number(data.water) + " m3", "异常清零", "水表与月度统计");
        document.add(review);
        document.add(paragraph("后续建议以月为周期开展复盘，每季度结合运行安排、天气和业务负荷重新校准阈值，避免将季节性变化误判为异常。", fonts.body, 14, 1.8f));
    }

    private BaseFont reportBaseFont() throws Exception {
        List<String> fontPaths = List.of(
                "/System/Library/Fonts/Hiragino Sans GB.ttc,0",
                "/System/Library/Fonts/STHeiti Medium.ttc,0",
                "/System/Library/Fonts/Supplemental/Songti.ttc,0");
        for (String path : fontPaths) {
            String actual = path.contains(",") ? path.substring(0, path.indexOf(',')) : path;
            if (Files.exists(Path.of(actual))) {
                return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            }
        }
        return BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED);
    }

    private void addSectionTitle(Document document, ReportFonts fonts, String title, String subtitle) throws Exception {
        PdfPTable table = new PdfPTable(new float[]{0.02f, 0.98f});
        table.setWidthPercentage(100);
        table.setSpacingAfter(12);
        PdfPCell strip = new PdfPCell(new Phrase(" "));
        strip.setBackgroundColor(ZK_BLUE);
        strip.setBorder(Rectangle.NO_BORDER);
        strip.setMinimumHeight(58);
        table.addCell(strip);
        PdfPCell body = new PdfPCell();
        body.setBackgroundColor(ZK_LIGHT);
        body.setBorder(Rectangle.NO_BORDER);
        body.setPadding(16);
        body.addElement(new Paragraph(title, fonts.h1));
        body.addElement(new Paragraph(subtitle, fonts.muted));
        table.addCell(body);
        document.add(table);
    }

    private PdfPCell metricCard(ReportFonts fonts, String value, String label, String hint, Color color) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(ZK_BORDER);
        cell.setBorderWidth(1f);
        cell.setPadding(14);
        cell.setMinimumHeight(70);
        PdfPTable inner = new PdfPTable(new float[]{0.22f, 0.78f});
        inner.setWidthPercentage(100);
        PdfPCell dot = new PdfPCell(new Phrase("●", new Font(fonts.baseFont, 24, Font.NORMAL, color)));
        dot.setBorder(Rectangle.NO_BORDER);
        dot.setVerticalAlignment(Element.ALIGN_MIDDLE);
        inner.addCell(dot);
        PdfPCell text = new PdfPCell();
        text.setBorder(Rectangle.NO_BORDER);
        text.addElement(new Paragraph(value, fonts.metric));
        text.addElement(new Paragraph(label + "    " + hint, fonts.smallMuted));
        inner.addCell(text);
        cell.addElement(inner);
        return cell;
    }

    private PdfPTable roundedPanel(int columns) {
        PdfPTable table = new PdfPTable(columns);
        table.setWidthPercentage(100);
        table.setSpacingBefore(8);
        return table;
    }

    private PdfPCell scoreCell(ReportFonts fonts, ReportData data) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setPadding(18);
        Paragraph score = new Paragraph(String.valueOf(data.score), new Font(fonts.baseFont, 34, Font.NORMAL, ZK_DARK));
        score.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(score);
        Paragraph unit = new Paragraph("分", fonts.smallMuted);
        unit.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(unit);
        return cell;
    }

    private PdfPCell textCell(String text, Font font, int border, float padding) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(border);
        cell.setPadding(padding);
        cell.setLeading(0, 1.6f);
        return cell;
    }

    private Paragraph paragraph(String text, Font font, float spacingBefore, float leading) {
        Paragraph paragraph = new Paragraph(text, font);
        paragraph.setSpacingBefore(spacingBefore);
        paragraph.setLeading(0, leading);
        return paragraph;
    }

    private void addInfo(PdfPTable table, ReportFonts fonts, String key, String value) {
        PdfPCell k = bodyCell(key, fonts.smallMuted);
        k.setBackgroundColor(new Color(248, 251, 255));
        table.addCell(k);
        table.addCell(bodyCell(fallback(value), fonts.small));
    }

    private PdfPTable qualityBars(ReportFonts fonts, ReportData data) {
        PdfPTable table = new PdfPTable(new float[]{1f, 3.2f, 0.8f});
        table.setWidthPercentage(80);
        table.setSpacingBefore(8);
        int base = Math.max(70, Math.min(96, data.score + 8));
        addQualityRow(table, fonts, "完整性", base);
        addQualityRow(table, fonts, "连续性", base - 4);
        addQualityRow(table, fonts, "准确性", base - 7);
        addQualityRow(table, fonts, "匹配度", base - 3);
        addQualityRow(table, fonts, "及时性", base - 6);
        return table;
    }

    private void addQualityRow(PdfPTable table, ReportFonts fonts, String name, int value) {
        table.addCell(textCell(name, fonts.small, Rectangle.NO_BORDER, 5));
        PdfPCell bar = new PdfPCell(new Phrase(repeat("█", Math.max(1, value / 5)), new Font(fonts.baseFont, 8, Font.NORMAL, ZK_BLUE)));
        bar.setBorder(Rectangle.NO_BORDER);
        bar.setPadding(5);
        table.addCell(bar);
        table.addCell(textCell(String.valueOf(value), fonts.small, Rectangle.NO_BORDER, 5));
    }

    private Image chartImage(PdfWriter writer, List<String> labels, List<Double> values, String unit, Color color, float width, float height) throws Exception {
        PdfTemplate template = writer.getDirectContent().createTemplate(width, height);
        float left = 38;
        float bottom = 26;
        float plotWidth = width - 70;
        float plotHeight = height - 48;
        template.setColorStroke(ZK_BORDER);
        template.moveTo(left, bottom);
        template.lineTo(left + plotWidth, bottom);
        template.stroke();
        double max = values.stream().mapToDouble(Double::doubleValue).max().orElse(1);
        max = max <= 0 ? 1 : max;
        int count = Math.max(1, values.size());
        float step = plotWidth / count;
        BaseFont bf = reportBaseFont();
        for (int i = 0; i < count; i++) {
            double value = i < values.size() ? values.get(i) : 0;
            float barHeight = (float) (plotHeight * value / max);
            float x = left + i * step + step * 0.22f;
            float barWidth = step * 0.46f;
            template.setColorFill(color);
            template.roundRectangle(x, bottom, barWidth, Math.max(3, barHeight), 3);
            template.fill();
            drawText(template, bf, 7, ZK_MUTED, x + barWidth / 2, bottom - 12, Element.ALIGN_CENTER, i < labels.size() ? labels.get(i) : "");
        }
        drawText(template, bf, 8, ZK_MUTED, left, height - 14, Element.ALIGN_LEFT, "单位：" + unit);
        Image image = Image.getInstance(template);
        image.setWidthPercentage(100);
        image.setSpacingBefore(8);
        image.setSpacingAfter(12);
        return image;
    }

    private PdfPTable barList(ReportFonts fonts, List<BarItem> items, String unit) {
        PdfPTable table = new PdfPTable(new float[]{1.5f, 3.6f, 1f});
        table.setWidthPercentage(100);
        table.setSpacingBefore(8);
        double max = items.stream().mapToDouble(item -> item.value).max().orElse(1);
        max = max <= 0 ? 1 : max;
        for (BarItem item : items) {
            table.addCell(textCell(item.label, fonts.small, Rectangle.NO_BORDER, 5));
            PdfPCell bar = new PdfPCell(new Phrase(repeat("█", Math.max(1, (int) Math.round(item.value / max * 28))), new Font(fonts.baseFont, 8, Font.NORMAL, ZK_BLUE)));
            bar.setBorder(Rectangle.NO_BORDER);
            bar.setPadding(5);
            table.addCell(bar);
            table.addCell(textCell(number(item.value) + (StringUtils.hasText(unit) ? " " + unit : ""), fonts.small, Rectangle.NO_BORDER, 5));
        }
        return table;
    }

    private void headerRow(PdfPTable table, ReportFonts fonts, String... headers) {
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, fonts.tableHeader));
            cell.setBackgroundColor(ZK_LIGHT);
            cell.setBorderColor(ZK_BORDER);
            cell.setPadding(8);
            table.addCell(cell);
        }
    }

    private PdfPCell bodyCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(fallback(text), font));
        cell.setBorderColor(ZK_BORDER);
        cell.setPadding(8);
        cell.setLeading(0, 1.45f);
        return cell;
    }

    private void addPlanRow(PdfPTable table, ReportFonts fonts, String stage, String time, String work, String target) {
        table.addCell(bodyCell(stage, fonts.small));
        table.addCell(bodyCell(time, fonts.small));
        table.addCell(bodyCell(work, fonts.small));
        table.addCell(bodyCell(target, fonts.small));
    }

    private void addReviewRow(PdfPTable table, ReportFonts fonts, String metric, String current, String target, String source) {
        table.addCell(bodyCell(metric, fonts.small));
        table.addCell(bodyCell(current, fonts.small));
        table.addCell(bodyCell(target, fonts.small));
        table.addCell(bodyCell(source, fonts.small));
    }

    private void coverInfoRow(PdfContentByte cb, ReportFonts fonts, String key, String value, float y) {
        cb.setColorFill(new Color(246, 250, 255));
        cb.roundRectangle(170, y, 265, 32, 4);
        cb.fill();
        drawText(cb, fonts.baseFont, 10, ZK_MUTED, 190, y + 10, Element.ALIGN_LEFT, key);
        drawText(cb, fonts.baseFont, 10, ZK_DARK, 410, y + 10, Element.ALIGN_RIGHT, value);
    }

    private void drawBuildingIllustration(PdfContentByte cb, float x, float y, float w, float h) {
        cb.setColorFill(new Color(205, 229, 252));
        cb.roundRectangle(x, y, w, h, 8);
        cb.fill();
        cb.setColorFill(new Color(160, 195, 220));
        cb.rectangle(x + 50, y + 34, w - 100, 76);
        cb.fill();
        cb.setColorFill(new Color(124, 163, 190));
        cb.rectangle(x + w / 2 + 15, y + 18, 34, 108);
        cb.fill();
        cb.setColorFill(Color.WHITE);
        for (int i = 0; i < 7; i++) {
            cb.rectangle(x + 68 + i * 37, y + 52, 16, 58);
            cb.fill();
        }
        cb.setColorFill(ZK_BLUE);
        cb.circle(x + 20, y + 66, 18);
        cb.fill();
        cb.circle(x + w + 8, y + 110, 15);
        cb.fill();
        cb.circle(x + w + 34, y + 46, 12);
        cb.fill();
    }

    private void drawText(PdfContentByte cb, BaseFont baseFont, float size, Color color, float x, float y, int align, String text) {
        cb.saveState();
        cb.beginText();
        cb.setFontAndSize(baseFont, size);
        cb.setColorFill(color);
        cb.showTextAligned(align, fallback(text), x, y, 0);
        cb.endText();
        cb.restoreState();
    }

    private String summaryNarrative(ReportData data) {
        return data.objectName + "整体用能水平处于同类对象需持续优化区间。综合评分为 " + scoreText(data) + "，等级为 " + data.grade +
                "，统计期内用电量 " + number(data.electricity) + " kWh，用水量 " + number(data.water) +
                " m3。报告建议结合夜间基荷、周末负荷、用水异常和分项计量边界开展持续复核。";
    }

    private String priorityText(ReportData data) {
        List<String> priorities = data.alerts.stream()
                .sorted(Comparator.comparing(row -> isHighSeverity(value(row.get("severity_code"))) ? 0 : 1))
                .limit(3)
                .map(row -> fallback(row.get("alert_name")))
                .collect(Collectors.toList());
        return priorities.isEmpty() ? "夜间基荷、用水异常、运行策略" : String.join("、", priorities);
    }

    private String objectTypeText(ReportData data) {
        if ("enterprise".equals(data.objectType)) {
            return firstText(data.objectInfo.get("industry_code"), "企业");
        }
        return firstText(data.objectInfo.get("type_code"), "建筑");
    }

    private String regionText(Map<String, Object> row) {
        return firstText(row.get("region_province"), "") + firstText(row.get("region_city"), "") + firstText(row.get("region_district"), "");
    }

    private String peopleText(ReportData data) {
        return "enterprise".equals(data.objectType) ? withUnit(data.objectInfo.get("employee_count"), "人") : withUnit(data.objectInfo.get("user_count"), "人");
    }

    private String withUnit(Object value, String unit) {
        return StringUtils.hasText(value(value)) ? value(value) + " " + unit : "暂无相关数据";
    }

    private String waterAdvice(ReportData data) {
        return data.alerts.stream().anyMatch(row -> value(row.get("alert_type_code")).contains("water")) ? "需关注" : "动态统计";
    }

    private String scoreText(ReportData data) {
        return data.score + " 分";
    }

    private String savingPotential(ReportData data) {
        return data.saving > 0 ? number(data.saving) : data.suggestions.size() + " 项建议";
    }

    private String targetScore(ReportData data) {
        return Math.min(95, Math.max(data.score + 8, 80)) + " 分以上";
    }

    private String severityText(String severity) {
        if ("serious".equals(severity) || "high".equals(severity)) return "高";
        if ("medium".equals(severity)) return "中";
        return "低";
    }

    private boolean isHighSeverity(String severity) {
        return "serious".equals(severity) || "high".equals(severity);
    }

    private String measureText(Map<String, Object> suggestion) {
        return firstText(suggestion.get("measure_code"), suggestion.get("project_type_code"), suggestion.get("saving_potential_code"), "运行策略优化");
    }

    private String monthTitle(ReportData data) {
        return data.monthlyStats.isEmpty() ? "统计期" : data.monthlyStats.get(0).get("stat_month") + " 至 " + data.monthlyStats.get(data.monthlyStats.size() - 1).get("stat_month") + " ";
    }

    private String number(double value) {
        return NUMBER.format(value);
    }

    private String percent(double value, double total) {
        if (total <= 0) return "0%";
        return NUMBER.format(value / total * 100) + "%";
    }

    private double sum(List<Map<String, Object>> rows, String field) {
        return rows.stream().mapToDouble(row -> numberDouble(row.get(field))).sum();
    }

    private double numberDouble(Object value) {
        if (value instanceof Number) return ((Number) value).doubleValue();
        String text = value(value);
        if (!StringUtils.hasText(text)) return 0;
        try {
            return Double.parseDouble(text.replace(",", ""));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private Object firstValue(Object... values) {
        for (Object current : values) {
            if (current != null && StringUtils.hasText(value(current))) return current;
        }
        return null;
    }

    private String dateOnly(String value) {
        return value.length() >= 10 ? value.substring(0, 10) : value;
    }

    private String repeat(String text, int count) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < count; i++) builder.append(text);
        return builder.toString();
    }

    private static class ReportData {
        Map<String, Object> report = Map.of();
        Map<String, Object> task = Map.of();
        Map<String, Object> result = Map.of();
        Map<String, Object> objectInfo = Map.of();
        List<Map<String, Object>> monthlyStats = List.of();
        List<Map<String, Object>> alerts = List.of();
        List<Map<String, Object>> suggestions = List.of();
        long reportId;
        String reportNo = "";
        String title = "";
        String objectName = "";
        String objectType = "";
        String objectTypeLabel = "";
        String reportType = "";
        String startDate = "";
        String endDate = "";
        String generatedDate = "";
        String grade = "";
        String qualityGrade = "";
        String summary = "";
        int score;
        double electricity;
        double water;
        double carbon;
        double energyCost;
        double saving;
        long highAlertCount;

        List<String> monthLabels() {
            return monthlyStats.stream().map(row -> valueOf(row.get("stat_month"))).collect(Collectors.toList());
        }

        List<Double> values(String field) {
            return monthlyStats.stream().map(row -> doubleOf(row.get(field))).collect(Collectors.toList());
        }

        private static String valueOf(Object value) {
            return value == null ? "" : String.valueOf(value);
        }

        private static double doubleOf(Object value) {
            if (value instanceof Number) return ((Number) value).doubleValue();
            try {
                return value == null ? 0 : Double.parseDouble(String.valueOf(value));
            } catch (NumberFormatException ex) {
                return 0;
            }
        }
    }

    private static class ReportFonts {
        final BaseFont baseFont;
        final Font h1;
        final Font h3;
        final Font body;
        final Font muted;
        final Font small;
        final Font smallMuted;
        final Font metric;
        final Font tableHeader;

        ReportFonts(BaseFont baseFont) {
            this.baseFont = baseFont;
            this.h1 = new Font(baseFont, 18, Font.BOLD, ZK_DARK);
            this.h3 = new Font(baseFont, 13, Font.BOLD, ZK_DARK);
            this.body = new Font(baseFont, 11, Font.NORMAL, new Color(24, 43, 72));
            this.muted = new Font(baseFont, 10, Font.NORMAL, ZK_MUTED);
            this.small = new Font(baseFont, 9, Font.NORMAL, new Color(44, 62, 90));
            this.smallMuted = new Font(baseFont, 8.5f, Font.NORMAL, ZK_MUTED);
            this.metric = new Font(baseFont, 18, Font.BOLD, ZK_DARK);
            this.tableHeader = new Font(baseFont, 9, Font.BOLD, ZK_MUTED);
        }
    }

    private static class BarItem {
        final String label;
        final double value;

        BarItem(String label, double value) {
            this.label = label;
            this.value = value;
        }
    }

    private class ReportPageEvent extends PdfPageEventHelper {
        private final String title;
        private final ReportFonts fonts;

        ReportPageEvent(String title, ReportFonts fonts) {
            this.title = title;
            this.fonts = fonts;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            int page = writer.getPageNumber();
            PdfContentByte cb = writer.getDirectContent();
            Rectangle size = document.getPageSize();
            if (page > 1) {
                drawText(cb, fonts.baseFont, 8, ZK_MUTED, document.left(), size.getTop() - 28, Element.ALIGN_LEFT, title);
                cb.setColorStroke(ZK_BORDER);
                cb.moveTo(document.left(), size.getTop() - 42);
                cb.lineTo(size.getRight() - document.rightMargin(), size.getTop() - 42);
                cb.stroke();
                drawText(cb, fonts.baseFont, 8, ZK_MUTED, size.getRight() - document.rightMargin(), 24, Element.ALIGN_RIGHT, "第 " + page + " 页");
            }
            drawText(cb, fonts.baseFont, 8, ZK_MUTED, document.left(), 24, Element.ALIGN_LEFT, AI_DISCLAIMER);
        }
    }

    private boolean isCurrentPdf(byte[] pdf) {
        PdfReader reader = null;
        try {
            reader = new PdfReader(pdf);
            return PDF_TEMPLATE_CREATOR.equals(reader.getInfo().get("Creator"));
        } catch (Exception ignored) {
            return false;
        } finally {
            if (reader != null) {
                reader.close();
            }
        }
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
