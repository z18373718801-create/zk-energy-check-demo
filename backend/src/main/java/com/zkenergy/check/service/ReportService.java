package com.zkenergy.check.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
            throw new IllegalArgumentException("报告不存在");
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
        refreshSections(reportId, task);
        jdbcTemplate.update("UPDATE check_task SET status_code = 'reported', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", taskId);
        generatePdf(reportId);
        return getReport(reportId);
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
            long fileId = insertFile(filename, String.valueOf(report.get("name")) + ".pdf", pdf.length, file.toString());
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
                    "INSERT INTO report_record (report_no, name, type_code, check_task_id, object_type, building_id, enterprise_id, engineer_id, status_code, conclusion, generated_at) VALUES (?, ?, ?, ?, ?, ?, ?, 3, 'ready', ?, '2026-06-25 10:00:00')",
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

    private void refreshSections(long reportId, Map<String, Object> task) {
        jdbcTemplate.update("UPDATE report_section SET deleted = 1 WHERE report_id = ?", reportId);
        Map<String, Object> result = resultForTask(number(task.get("id")));
        String objectName = objectName(task);
        List<String[]> sections = List.of(
                new String[]{"cover", "封面", objectName + "能效诊断报告，统计截止日期为2026-06-25。"},
                new String[]{"object", "体检对象说明", objectName + "已完成对象建档、设备测点维护和能耗数据接入。"},
                new String[]{"quality", "数据质量评价", "数据质量等级：" + value(result.get("quality_grade_code")) + "，可支撑本次诊断分析。"},
                new String[]{"energy", "能源消费总览", "本报告汇总用电、用水、用气、碳排估算和费用信息，用于识别重点能耗环节。"},
                new String[]{"alerts", "异常问题清单", "本次诊断形成异常问题，可在异常问题清单页面继续确认、整改和导出。"},
                new String[]{"score", "建筑能效评分", "综合评分：" + value(result.get("score")) + "，等级：" + value(result.get("grade_code")) + "。"},
                new String[]{"projects", "推荐项目", "系统已根据异常问题生成节能项目建议，建议优先推进高潜力项目。"},
                new String[]{"conclusion", "诊断结论", value(result.get("summary"))}
        );
        int sort = 1;
        for (String[] section : sections) {
            jdbcTemplate.update("INSERT INTO report_section (report_id, section_code, title, content, sort_order) VALUES (?, ?, ?, ?, ?)",
                    reportId, section[0], section[1], section[2], sort++);
        }
    }

    private Map<String, Object> resultForTask(long taskId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT * FROM check_result WHERE check_task_id = ? AND deleted = 0 ORDER BY id DESC LIMIT 1", taskId);
        return rows.isEmpty() ? Map.of("score", 78, "grade_code", "B", "quality_grade_code", "B", "summary", "该对象存在阶段性用能偏高现象，建议结合运维计划复核。") : rows.get(0);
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
