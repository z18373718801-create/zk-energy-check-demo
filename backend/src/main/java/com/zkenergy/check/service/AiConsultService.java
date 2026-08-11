package com.zkenergy.check.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AiConsultService {
    private static final int MAX_QUESTION_LENGTH = 1000;
    private static final int MAX_ROWS = 50;
    private static final int MAX_REPORTS = 5;
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String EMPTY_ANSWER = "现有已生成报告中没有提供相关信息。";
    private static final Set<String> ALLOWED_TABLES = new LinkedHashSet<>(Arrays.asList(
            "customer", "building", "enterprise", "device", "measure_point",
            "energy_data", "energy_daily_stat", "energy_monthly_stat", "energy_profile",
            "data_quality_check", "data_quality_issue", "check_task", "diagnosis_alert",
            "report_record", "project_suggestion"
    ));
    private static final Map<String, List<String>> DOMAIN_TABLES = Map.of(
            "customer", Arrays.asList("customer", "building", "enterprise", "device", "measure_point", "energy_daily_stat", "energy_monthly_stat"),
            "building", Arrays.asList("customer", "building", "device", "measure_point", "energy_daily_stat", "energy_monthly_stat", "energy_profile", "diagnosis_alert", "report_record", "project_suggestion"),
            "enterprise", Arrays.asList("customer", "enterprise", "device", "measure_point", "energy_daily_stat", "energy_monthly_stat", "energy_profile", "diagnosis_alert", "report_record", "project_suggestion"),
            "check_task", Arrays.asList("check_task", "data_quality_check", "data_quality_issue", "diagnosis_alert", "report_record", "project_suggestion")
    );
    private static final Pattern LIMIT_PATTERN = Pattern.compile("\\s+limit\\s+\\d+(\\s*,\\s*\\d+|\\s+offset\\s+\\d+)?\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FENCE_PATTERN = Pattern.compile("```(?:sql|json)?\\s*|```", Pattern.CASE_INSENSITIVE);
    private static final String REPORT_SYSTEM_PROMPT = "你是振坤AI能效顾问，负责基于系统中已生成的能效诊断报告回答问题。\n" +
            "回答必须优先依据提供的报告检索内容，可以跨多份报告综合归纳。\n" +
            "如果用户问到客户、建筑、企业、设备、测点、能耗、异常、项目建议或报告结论，先判断检索内容是否包含相关依据。\n" +
            "可以根据当前会话历史理解“这个、它、上述、继续、这些”等指代。\n" +
            "不得使用外部知识补充报告中不存在的数据，不得编造月份、数值、设备、异常或结论。\n" +
            "如果检索内容没有问题所需的信息，必须明确回答：“现有已生成报告中没有提供相关信息。”\n" +
            "回答要使用中文 Markdown，先给结论，再列关键依据；涉及数值时保留单位，并说明依据来自哪份报告或章节。";
    private static final String COMBINED_SYSTEM_PROMPT = "你是振坤AI能效顾问，需要同时参考数据库查询结果和已生成报告检索内容回答问题。\n" +
            "数据库查询结果代表系统当前业务档案、能耗统计、告警和项目建议等结构化数据；已生成报告代表历史体检报告中的诊断结论、异常分析、整改建议和报告原文依据。\n" +
            "请自行判断哪类依据更适合当前问题：问当前数量、列表、明细、排名、某月能耗时优先使用数据库结果；问报告结论、诊断原因、整改建议、体检评价时优先使用报告内容，并可结合数据库结果校验。\n" +
            "如果两类依据都有价值，要综合回答；如果两类依据不一致，要说明“数据库当前结果”和“报告内容”存在差异，不要强行合并。\n" +
            "不得使用外部知识，不得编造月份、数值、对象、设备、异常、报告或结论。\n" +
            "回答使用中文 Markdown，先给结论，再列关键依据；引用报告内容时写出报告名称或报告编号；引用数据库结果时说明来自当前数据库查询。";

    private final JdbcTemplate jdbcTemplate;
    private final ReportService reportService;
    private final AiClient aiClient;
    private final AiSafetyService aiSafetyService;
    private final SensitiveContentService sensitiveContentService;

    public AiConsultService(JdbcTemplate jdbcTemplate, ReportService reportService, AiClient aiClient,
                            AiSafetyService aiSafetyService, SensitiveContentService sensitiveContentService) {
        this.jdbcTemplate = jdbcTemplate;
        this.reportService = reportService;
        this.aiClient = aiClient;
        this.aiSafetyService = aiSafetyService;
        this.sensitiveContentService = sensitiveContentService;
    }

    public List<Map<String, Object>> sessions(String username) {
        ensureTables();
        Long userId = aiSafetyService.userId(username);
        List<Map<String, Object>> sessions = jdbcTemplate.queryForList(
                "SELECT id, title, created_at, updated_at FROM ai_chat_session " +
                        "WHERE (user_id = ? OR (user_id IS NULL AND username = ?)) AND deleted = 0 ORDER BY updated_at DESC, id DESC LIMIT 50",
                userId, username).stream().map(this::sessionMap).collect(Collectors.toList());
        for (Map<String, Object> session : sessions) {
            session.put("messages", messages(number(session.get("id"))));
        }
        return sessions;
    }

    public Map<String, Object> createSession(String username) {
        ensureTables();
        jdbcTemplate.update("INSERT INTO ai_chat_session (username, title) VALUES (?, '新会话')", username);
        Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        if (id != null) jdbcTemplate.update("UPDATE ai_chat_session SET user_id = ? WHERE id = ?", aiSafetyService.userId(username), id);
        return session(id == null ? 0L : id, username);
    }

    public void deleteSession(String username, long sessionId) {
        ensureTables();
        jdbcTemplate.update("UPDATE ai_chat_message SET deleted = 1 WHERE session_id = ?", sessionId);
        jdbcTemplate.update("UPDATE ai_chat_session SET deleted = 1, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND (user_id = ? OR (user_id IS NULL AND username = ?))",
                sessionId, aiSafetyService.userId(username), username);
    }

    public Map<String, Object> consult(String username, Map<String, Object> body) {
        ensureTables();
        long started = System.currentTimeMillis();
        String question = questionFrom(body);
        String domain = body == null ? "" : value(body.get("domain"));
        long sessionId = resolveSession(username, body == null ? null : body.get("sessionId"));
        Long userId = aiSafetyService.userId(username);
        SensitiveContentService.ScanResult inputScan = sensitiveContentService.scan(question, "USER_INPUT");
        if (!"PASSED".equals(inputScan.getStatus())) {
            String finalStatus = "REJECTED".equals(inputScan.getStatus()) ? "REJECTED" : "PENDING";
            String humanStatus = "REJECTED".equals(inputScan.getStatus()) ? "NOT_REQUIRED" : "PENDING";
            aiSafetyService.recordAudit(userId, sessionId, null, null, "USER_INPUT", question, null, inputScan,
                    inputScan.getStatus(), humanStatus, finalStatus);
            throw new SensitiveContentException(
                    "REJECTED".equals(inputScan.getStatus()) ? "SENSITIVE_CONTENT" : "CONTENT_REVIEW_REQUIRED",
                    inputScan.getStatus(), inputScan.getCategories(), "内容包含敏感信息，暂不能继续 AI 咨询");
        }
        String history = conversationHistoryPrompt(sessionId);
        long userMessageId = insertMessage(sessionId, "user", question, null);
        Map<String, Object> result;
        try {
            result = consultWithReportAndSql(question, domain, history, started);
        } catch (RuntimeException ex) {
            // The input already passed the machine safety check. Preserve that
            // audit result even when the downstream AI provider is unavailable.
            aiSafetyService.recordAudit(userId, sessionId, userMessageId, null, "USER_INPUT", null, null, inputScan,
                    "PASSED", "NOT_REQUIRED", "PASSED");
            throw ex;
        }
        String answer = String.valueOf(result.get("answer"));
        SensitiveContentService.ScanResult outputScan = sensitiveContentService.scan(answer, "AI_OUTPUT");
        if (!"PASSED".equals(outputScan.getStatus())) {
            String finalStatus = "REJECTED".equals(outputScan.getStatus()) ? "REJECTED" : "PENDING";
            String humanStatus = "REJECTED".equals(outputScan.getStatus()) ? "NOT_REQUIRED" : "PENDING";
            aiSafetyService.recordAudit(userId, sessionId, userMessageId, null, "AI_OUTPUT", null, answer, outputScan,
                    outputScan.getStatus(), humanStatus, finalStatus);
            throw new SensitiveContentException(
                    "REJECTED".equals(outputScan.getStatus()) ? "AI_OUTPUT_BLOCKED" : "AI_OUTPUT_REVIEW_REQUIRED",
                    outputScan.getStatus(), outputScan.getCategories(), "AI 生成内容未通过安全审核，原文未展示");
        }
        long assistantMessageId = insertMessage(sessionId, "assistant", String.valueOf(result.get("answer")), result);
        // Keep separate machine-audit records for the user input and generated output.
        // They are intentionally written independently so a blocked/reviewed request
        // remains auditable even when the AI call fails or a later step is rejected.
        aiSafetyService.recordAudit(userId, sessionId, userMessageId, null, "USER_INPUT", null, null, inputScan,
                "PASSED", "NOT_REQUIRED", "PASSED");
        aiSafetyService.recordAudit(userId, sessionId, userMessageId, assistantMessageId, "AI_OUTPUT", null, null, outputScan,
                "PASSED", "NOT_REQUIRED", "PASSED");
        String title = title(question);
        jdbcTemplate.update("UPDATE ai_chat_session SET title = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND username = ?",
                title, sessionId, username);
        result.put("sessionId", String.valueOf(sessionId));
        result.put("title", title);
        result.put("userMessageId", String.valueOf(userMessageId));
        result.put("assistantMessageId", String.valueOf(assistantMessageId));
        return result;
    }

    private Map<String, Object> consultWithReportAndSql(String question, String domain, String history, long started) {
        List<ReportCandidate> candidates = searchReports(reportSearchQuery(question, history));
        String reportContext = candidates.isEmpty() ? "" : buildContext(candidates);
        SqlQueryResult sqlResult = queryDatabase(question, domain, history);
        String answer = aiClient.chat(COMBINED_SYSTEM_PROMPT, combinedUserPrompt(history, question, reportContext, sqlResult));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("question", question);
        result.put("answer", StringUtils.hasText(answer) ? answer : "已完成数据库和报告检索，请查看下方结果。");
        result.put("basis", "report_and_database");
        result.put("sources", sources(candidates));
        result.put("sql", sqlResult.sql);
        result.put("columns", sqlResult.columns);
        result.put("rows", sqlResult.rows);
        result.put("rowCount", sqlResult.rows.size());
        result.put("limited", sqlResult.limited);
        result.put("elapsedMs", System.currentTimeMillis() - started);
        result.put("objectContext", sqlResult.objectContext);
        if (StringUtils.hasText(sqlResult.error)) {
            result.put("databaseQueryStatus", "failed");
            result.put("databaseQueryMessage", sqlResult.error);
        } else {
            result.put("databaseQueryStatus", "success");
        }
        return result;
    }

    private String reportSearchQuery(String question, String history) {
        String q = normalize(question);
        boolean followUp = containsAny(q, "它", "这个", "该", "上述", "这些", "继续");
        return followUp ? history + "\n" + question : question;
    }

    private boolean shouldTryReportFirst(String question, String history) {
        String q = normalize(question);
        String h = normalize(history);
        boolean reportIntent = containsAny(q, "报告", "体检", "诊断", "结论", "评分", "等级", "整改", "改造建议", "项目建议", "异常", "告警", "问题原因", "优先处理");
        if (reportIntent) return true;

        boolean followUpToReport = containsAny(q, "它", "这个", "该", "上述", "这些", "继续") && containsAny(h, "报告", "体检", "诊断", "依据报告");
        if (followUpToReport) return true;

        boolean genericCatalog = containsAny(q, "当前系统有哪些", "系统有哪些", "有哪些客户", "多少客户", "客户列表", "建筑列表", "企业列表", "设备列表", "测点列表");
        if (genericCatalog) return false;

        boolean metricIntent = containsAny(q, "用电", "电量", "用水", "水量", "用气", "气量", "能耗", "碳排", "费用");
        boolean specificObject = containsAny(q, "楼", "研发楼", "园", "园区", "中心", "医院", "学院", "公司", "有限公司", "企业", "工厂", "b座");
        return metricIntent && specificObject;
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(normalize(keyword))) return true;
        }
        return false;
    }

    private boolean hasUsefulReportAnswer(String answer) {
        return StringUtils.hasText(answer) && !answer.contains(EMPTY_ANSWER) && !answer.contains("没有提供相关信息");
    }

    private void ensureTables() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS ai_chat_session (" +
                "id BIGINT PRIMARY KEY AUTO_INCREMENT," +
                "user_id BIGINT NULL," +
                "username VARCHAR(80) NOT NULL," +
                "title VARCHAR(200) NOT NULL DEFAULT '新会话'," +
                "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP," +
                "deleted TINYINT NOT NULL DEFAULT 0," +
                "KEY idx_ai_chat_session_user_time (username, deleted, updated_at)" +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS ai_chat_message (" +
                "id BIGINT PRIMARY KEY AUTO_INCREMENT," +
                "session_id BIGINT NOT NULL," +
                "role_code VARCHAR(30) NOT NULL," +
                "content TEXT NOT NULL," +
                "result_json LONGTEXT NULL," +
                "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "deleted TINYINT NOT NULL DEFAULT 0," +
                "KEY idx_ai_chat_message_session_time (session_id, deleted, created_at)," +
                "CONSTRAINT fk_ai_chat_message_session FOREIGN KEY (session_id) REFERENCES ai_chat_session(id)" +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    }

    private Map<String, Object> session(long id, String username) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, title, created_at, updated_at FROM ai_chat_session WHERE id = ? AND (user_id = ? OR (user_id IS NULL AND username = ?)) AND deleted = 0",
                id, aiSafetyService.userId(username), username);
        if (rows.isEmpty()) return Map.of();
        Map<String, Object> session = sessionMap(rows.get(0));
        session.put("messages", messages(id));
        return session;
    }

    private Map<String, Object> sessionMap(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(row.get("id")));
        result.put("title", value(row.get("title")));
        result.put("createdAt", row.get("created_at") == null ? "" : String.valueOf(row.get("created_at")));
        result.put("updatedAt", row.get("updated_at") == null ? "" : String.valueOf(row.get("updated_at")));
        return result;
    }

    private List<Map<String, Object>> messages(long sessionId) {
        return jdbcTemplate.queryForList(
                "SELECT id, role_code, content, result_json, created_at FROM ai_chat_message " +
                        "WHERE session_id = ? AND deleted = 0 ORDER BY created_at, id",
                sessionId).stream().map(this::messageMap).collect(Collectors.toList());
    }

    private Map<String, Object> messageMap(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(row.get("id")));
        result.put("role", value(row.get("role_code")));
        result.put("content", value(row.get("content")));
        result.put("createdAt", row.get("created_at") == null ? "" : String.valueOf(row.get("created_at")));
        String json = value(row.get("result_json"));
        if (StringUtils.hasText(json)) {
            try {
                result.put("result", JSON.readValue(json, new TypeReference<Map<String, Object>>() {}));
            } catch (Exception ignored) {
                result.put("result", null);
            }
        }
        return result;
    }

    private long resolveSession(String username, Object value) {
        long id = number(value);
        if (id > 0) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM ai_chat_session WHERE id = ? AND (user_id = ? OR (user_id IS NULL AND username = ?)) AND deleted = 0",
                    Integer.class,
                    id,
                    aiSafetyService.userId(username),
                    username);
            if (count != null && count > 0) return id;
        }
        Map<String, Object> session = createSession(username);
        return number(session.get("id"));
    }

    private long insertMessage(long sessionId, String role, String content, Object result) {
        jdbcTemplate.update("INSERT INTO ai_chat_message (session_id, role_code, content, result_json) VALUES (?, ?, ?, ?)",
                sessionId, role, content, result == null ? null : writeJson(result));
        Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return id == null ? 0L : id;
    }

    private String questionFrom(Map<String, Object> body) {
        if (body == null || !body.containsKey("question")) {
            throw new IllegalArgumentException("请输入需要分析的问题");
        }
        Object rawQuestion = body.get("question");
        if (!(rawQuestion instanceof String)) {
            throw new IllegalArgumentException("question 必须是字符串");
        }
        String question = ((String) rawQuestion).trim();
        if (!StringUtils.hasText(question)) {
            throw new IllegalArgumentException("请输入需要分析的问题");
        }
        if (question.length() > MAX_QUESTION_LENGTH) {
            throw new IllegalArgumentException("question 长度不能超过 " + MAX_QUESTION_LENGTH + " 个字符");
        }
        return question;
    }

    private String conversationHistoryPrompt(long sessionId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT role_code, content FROM ai_chat_message WHERE session_id = ? AND deleted = 0 ORDER BY created_at DESC, id DESC LIMIT 8",
                sessionId);
        if (rows.isEmpty()) return "无历史对话。";
        StringBuilder history = new StringBuilder();
        for (int i = rows.size() - 1; i >= 0; i--) {
            Map<String, Object> row = rows.get(i);
            history.append("user".equals(value(row.get("role_code"))) ? "用户：" : "助手：")
                    .append(value(row.get("content"))).append('\n');
        }
        return history.toString();
    }

    private List<ReportCandidate> searchReports(String query) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT r.id, r.report_no, r.name, r.object_type, r.conclusion, " +
                        "DATE_FORMAT(COALESCE(r.generated_at, r.created_at), '%Y-%m-%d') AS generated_date, " +
                        "COALESCE(b.name, e.name, r.name) AS object_name, t.name AS task_name " +
                        "FROM report_record r " +
                        "LEFT JOIN building b ON b.id = r.building_id AND b.deleted = 0 " +
                        "LEFT JOIN enterprise e ON e.id = r.enterprise_id AND e.deleted = 0 " +
                        "LEFT JOIN check_task t ON t.id = r.check_task_id AND t.deleted = 0 " +
                        "WHERE r.deleted = 0 " +
                        "ORDER BY COALESCE(r.generated_at, r.created_at) DESC, r.id DESC " +
                        "LIMIT 200");
        if (rows.isEmpty()) return List.of();

        List<ReportCandidate> candidates = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            long reportId = number(row.get("id"));
            String sections = sectionText(reportId);
            candidates.add(new ReportCandidate(row, score(query, row, sections)));
        }

        List<ReportCandidate> sorted = candidates.stream()
                .filter(candidate -> candidate.score > 0)
                .sorted(Comparator.comparingInt((ReportCandidate candidate) -> candidate.score).reversed()
                        .thenComparing(candidate -> number(candidate.row.get("id")), Comparator.reverseOrder()))
                .collect(Collectors.toList());
        if (sorted.isEmpty()) return List.of();
        int bestScore = sorted.get(0).score;
        if (bestScore >= 80) {
            sorted = sorted.stream()
                    .filter(candidate -> candidate.score >= Math.max(40, bestScore / 2))
                    .collect(Collectors.toList());
        }
        List<ReportCandidate> matched = sorted.stream()
                .limit(MAX_REPORTS)
                .collect(Collectors.toList());
        return matched;
    }

    private String sectionText(long reportId) {
        List<Map<String, Object>> sections = jdbcTemplate.queryForList(
                "SELECT title, content FROM report_section WHERE report_id = ? AND deleted = 0 ORDER BY sort_order",
                reportId);
        StringBuilder text = new StringBuilder();
        for (Map<String, Object> section : sections) {
            text.append(value(section.get("title"))).append('\n')
                    .append(value(section.get("content"))).append('\n');
        }
        return text.toString();
    }

    private int score(String query, Map<String, Object> row, String sections) {
        String q = normalize(query);
        String text = normalize(String.join("\n",
                value(row.get("report_no")),
                value(row.get("name")),
                value(row.get("object_name")),
                value(row.get("task_name")),
                value(row.get("object_type")),
                value(row.get("conclusion")),
                sections));
        int score = 0;
        score += exactMatchScore(q, value(row.get("object_name")), 80);
        score += exactMatchScore(q, value(row.get("name")), 40);
        score += exactMatchScore(q, value(row.get("report_no")), 40);
        score += exactMatchScore(q, value(row.get("task_name")), 25);
        if (text.contains(q) && q.length() >= 4) score += 30;
        for (String token : tokens(query)) {
            if (text.contains(normalize(token))) score += token.length() >= 4 ? 8 : 4;
        }
        return score;
    }

    private int exactMatchScore(String question, String value, int score) {
        String target = normalize(value);
        if (target.length() < 3) return 0;
        return question.contains(target) ? score : 0;
    }

    private Set<String> tokens(String question) {
        Set<String> result = new LinkedHashSet<>();
        String[] parts = question.split("[\\s,，。？?！!、；;：:（）()《》<>\\[\\]{}]+");
        for (String part : parts) {
            String token = part.trim();
            if (token.length() >= 2) result.add(token);
        }
        List<String> keywords = List.of("报告", "结论", "评分", "等级", "数据质量",
                "用电", "电量", "用水", "水量", "用气", "碳排", "费用", "能耗", "异常", "告警", "建议", "项目", "节能", "回收期");
        for (String keyword : keywords) {
            if (question.contains(keyword)) result.add(keyword);
        }
        return result;
    }

    private String buildContext(List<ReportCandidate> candidates) {
        int maxLength = Math.max(6000, aiClient.maxContextLength());
        int perReport = Math.max(2500, (maxLength - 1200) / Math.max(1, candidates.size()));
        StringBuilder context = new StringBuilder();
        context.append("【相关报告索引】\n");
        for (ReportCandidate candidate : candidates) {
            context.append("- 报告ID：").append(candidate.row.get("id"))
                    .append("；报告编号：").append(value(candidate.row.get("report_no")))
                    .append("；报告名称：").append(value(candidate.row.get("name")))
                    .append("；对象：").append(value(candidate.row.get("object_name")))
                    .append("；生成日期：").append(value(candidate.row.get("generated_date")))
                    .append('\n');
        }
        context.append('\n');
        for (ReportCandidate candidate : candidates) {
            long reportId = number(candidate.row.get("id"));
            context.append("【报告 ").append(reportId).append("：").append(value(candidate.row.get("name"))).append("】\n")
                    .append(reportService.buildReportContext(reportId, perReport))
                    .append("\n\n");
            if (context.length() >= maxLength) break;
        }
        if (context.length() > maxLength) {
            return context.substring(0, maxLength) + "\n【上下文因长度限制已截断】";
        }
        return context.toString();
    }

    private List<Map<String, Object>> sources(List<ReportCandidate> candidates) {
        return candidates.stream().map(candidate -> {
            Map<String, Object> source = new LinkedHashMap<>();
            source.put("reportId", String.valueOf(candidate.row.get("id")));
            source.put("reportNo", candidate.row.get("report_no"));
            source.put("reportName", candidate.row.get("name"));
            source.put("objectName", candidate.row.get("object_name"));
            source.put("generatedDate", candidate.row.get("generated_date"));
            return source;
        }).collect(Collectors.toList());
    }

    private Map<String, Object> sqlFallback(String question, String domain, String history, long started) {
        SqlQueryResult queryResult = queryDatabase(question, domain, history);
        if (StringUtils.hasText(queryResult.error)) {
            throw new IllegalArgumentException(queryResult.error);
        }
        String answer = aiClient.chat(answerSystemPrompt(history, question, queryResult.sql, queryResult.rows), "请基于查询结果生成简洁中文 Markdown 回答。");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("question", question);
        result.put("answer", StringUtils.hasText(answer) ? answer : "已完成查询，请查看下方结果。");
        result.put("basis", "database_sql");
        result.put("sources", List.of());
        result.put("sql", queryResult.sql);
        result.put("columns", queryResult.columns);
        result.put("rows", queryResult.rows);
        result.put("rowCount", queryResult.rows.size());
        result.put("limited", queryResult.limited);
        result.put("elapsedMs", System.currentTimeMillis() - started);
        result.put("objectContext", queryResult.objectContext);
        return result;
    }

    private SqlQueryResult queryDatabase(String question, String domain, String history) {
        Map<String, Object> objectContext = classifyObjectContext(history, question);
        try {
            String schema = schemaPrompt(domain);
            String rawSql = aiClient.chat(sqlSystemPrompt(schema, objectContextPrompt(objectContext)), sqlUserPrompt(history, question));
            String sql = normalizeSql(extractSql(rawSql));
            validateSql(sql);
            String limitedSql = forceLimit(sql);
            List<Map<String, Object>> rows = removeNullOnlyRows(jdbcTemplate.queryForList(limitedSql).stream()
                    .map(this::normalizeRow)
                    .collect(Collectors.toList()));
            List<String> columns = rows.isEmpty() ? List.of() : new ArrayList<>(rows.get(0).keySet());
            return new SqlQueryResult(limitedSql, columns, rows, true, "", objectContext);
        } catch (IllegalArgumentException ex) {
            return new SqlQueryResult("", List.of(), List.of(), false, ex.getMessage(), objectContext);
        }
    }

    private String combinedUserPrompt(String history, String question, String reportContext, SqlQueryResult sqlResult) {
        String rowsJson = writeJson(sqlResult.rows);
        String sourcesJson = writeJson(sqlResult.columns);
        StringBuilder prompt = new StringBuilder();
        prompt.append("【当前会话历史】\n").append(history).append("\n\n");
        prompt.append("【用户问题】\n").append(question).append("\n\n");
        prompt.append("【数据库查询】\n");
        if (StringUtils.hasText(sqlResult.error)) {
            prompt.append("数据库查询未成功：").append(sqlResult.error).append('\n');
        } else {
            prompt.append("SQL：").append(sqlResult.sql).append('\n');
            prompt.append("列：").append(sourcesJson == null ? "[]" : sourcesJson).append('\n');
            prompt.append("结果行数：").append(sqlResult.rows.size()).append(sqlResult.limited ? "（最多展示50行）" : "").append('\n');
            prompt.append("结果 JSON：").append(rowsJson == null ? "[]" : rowsJson).append('\n');
        }
        prompt.append("\n【已生成报告检索内容】\n");
        if (StringUtils.hasText(reportContext)) {
            prompt.append(reportContext);
        } else {
            prompt.append("未检索到与问题明显相关的已生成报告。");
        }
        prompt.append("\n\n【回答要求】\n");
        prompt.append("1. 同时评估数据库结果和报告内容是否能回答用户问题。\n");
        prompt.append("2. 如果数据库结果为空但报告有依据，可基于报告回答并说明数据库未查到结构化结果。\n");
        prompt.append("3. 如果报告无依据但数据库有结果，可基于数据库回答。\n");
        prompt.append("4. 如果两者都没有有效依据，直接说明当前系统暂无可支持该问题的数据，并给出可尝试的具体问法。\n");
        prompt.append("5. 不要在回答中暴露 SQL。");
        return prompt.toString();
    }

    private Map<String, Object> classifyObjectContext(String history, String question) {
        String raw = aiClient.chat(objectClassifierSystemPrompt(), history + "\n当前用户问题：" + question);
        Map<String, Object> context = parseJsonMap(raw);
        String objectName = value(context.get("objectName"));
        context.put("objectName", objectName);
        context.put("objectType", normalizeObjectType(value(context.get("objectType"))));
        context.put("intent", value(context.get("intent")));
        context.put("metric", value(context.get("metric")));
        context.put("timeRange", value(context.get("timeRange")));
        context.put("confidence", value(context.get("confidence")));
        context.put("reason", value(context.get("reason")));
        context.put("dbCandidates", objectNameCandidates(objectName));
        return context;
    }

    private String objectClassifierSystemPrompt() {
        return "你是能效体检系统的对象识别助手。只输出 JSON，不要输出 Markdown。\n" +
                "JSON 格式必须是：{\"objectName\":\"\",\"objectType\":\"customer|building|enterprise|device|measure_point|check_task|unknown\",\"intent\":\"\",\"metric\":\"\",\"timeRange\":\"\",\"confidence\":\"high|medium|low\",\"reason\":\"\"}。\n" +
                businessModelPrompt() +
                "识别规则：\n" +
                "1. 先判断当前用户问题中的核心对象名称和对象类型，再判断查询意图、能耗指标和时间范围。\n" +
                "2. 当问题是“某客户有哪些建筑/企业/对象/下级档案”时，objectType 应为 customer。\n" +
                "3. 当问题是“某对象的用电/用水/能耗/告警/画像/报告/项目建议”时，若名称包含楼、研发楼、馆、中心、B座、园区、工厂等，优先判为 building；若名称包含公司、有限公司、企业、厂等，优先判为 enterprise。\n" +
                "4. 不要把建筑或企业对象误判成 customer，除非用户明确说客户、用户、业主、单位名下。\n" +
                "5. objectName 只保留对象名称，不要包含日期、月份、指标、查询动作等文字。\n" +
                "6. 没有明确对象时 objectType=unknown，objectName 为空。";
    }

    private Map<String, Object> parseJsonMap(String content) {
        String cleaned = FENCE_PATTERN.matcher(content == null ? "" : content).replaceAll("").trim();
        try {
            return JSON.readValue(cleaned, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ignored) {
            return new LinkedHashMap<>();
        }
    }

    private String normalizeObjectType(String value) {
        Set<String> allowed = Set.of("customer", "building", "enterprise", "device", "measure_point", "check_task", "unknown");
        return allowed.contains(value) ? value : "unknown";
    }

    private List<Map<String, Object>> objectNameCandidates(String objectName) {
        if (!StringUtils.hasText(objectName)) return List.of();
        String pattern = "%" + escapeLike(objectName) + "%";
        List<Map<String, Object>> candidates = new ArrayList<>();
        candidates.addAll(candidateRows("SELECT 'customer' AS object_type, id, name FROM customer WHERE deleted = 0 AND name LIKE ? ESCAPE '\\\\' ORDER BY id LIMIT 5", pattern));
        candidates.addAll(candidateRows("SELECT 'building' AS object_type, id, name FROM building WHERE deleted = 0 AND name LIKE ? ESCAPE '\\\\' ORDER BY id LIMIT 5", pattern));
        candidates.addAll(candidateRows("SELECT 'enterprise' AS object_type, id, name FROM enterprise WHERE deleted = 0 AND name LIKE ? ESCAPE '\\\\' ORDER BY id LIMIT 5", pattern));
        candidates.addAll(candidateRows("SELECT 'device' AS object_type, id, name FROM device WHERE deleted = 0 AND name LIKE ? ESCAPE '\\\\' ORDER BY id LIMIT 5", pattern));
        candidates.addAll(candidateRows("SELECT 'measure_point' AS object_type, id, name FROM measure_point WHERE deleted = 0 AND name LIKE ? ESCAPE '\\\\' ORDER BY id LIMIT 5", pattern));
        return candidates;
    }

    private List<Map<String, Object>> candidateRows(String sql, String pattern) {
        return jdbcTemplate.queryForList(sql, pattern).stream().map(this::normalizeRow).collect(Collectors.toList());
    }

    private String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private String objectContextPrompt(Map<String, Object> context) {
        String json = writeJson(context);
        return "第一步对象识别结果（第二步生成 SQL 必须优先遵守）：\n" + (json == null ? "{}" : json) + "\n" +
                "使用要求：\n" +
                "1. 如果 objectType 是 customer，则优先从 customer.name 匹配，再通过 customer_id 关联下级建筑/企业。\n" +
                "2. 如果 objectType 是 building，则优先从 building.name 匹配，并使用 object_type='building' 与 building_id 过滤统计、告警、报告等对象数据。\n" +
                "3. 如果 objectType 是 enterprise，则优先从 enterprise.name 匹配，并使用 object_type='enterprise' 与 enterprise_id 过滤统计、告警、报告等对象数据。\n" +
                "4. 如果 dbCandidates 中存在候选记录，优先使用候选记录对应的表和 id/name，避免把对象名称错当成其他类型。\n";
    }

    private String sqlUserPrompt(String history, String question) {
        return history +
                "请根据历史对话理解当前问题中的“这个、它、上述、继续、这些”等引用，但只为当前用户问题生成一条 SQL。\n" +
                "当前用户问题：" + question;
    }

    private String schemaPrompt(String domain) {
        Set<String> tables = new LinkedHashSet<>();
        if (DOMAIN_TABLES.containsKey(domain)) tables.addAll(DOMAIN_TABLES.get(domain));
        else tables.addAll(ALLOWED_TABLES);
        List<Map<String, Object>> columns = jdbcTemplate.queryForList(
                "SELECT TABLE_NAME, COLUMN_NAME, DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS " +
                        "WHERE TABLE_SCHEMA = DATABASE() ORDER BY TABLE_NAME, ORDINAL_POSITION");
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> column : columns) {
            String table = value(column.get("TABLE_NAME"));
            if (!tables.contains(table)) continue;
            grouped.computeIfAbsent(table, key -> new ArrayList<>())
                    .add(column.get("COLUMN_NAME") + " " + column.get("DATA_TYPE"));
        }
        return grouped.entrySet().stream()
                .map(entry -> entry.getKey() + "(" + String.join(", ", entry.getValue()) + ")")
                .collect(Collectors.joining("\n"));
    }

    private String sqlSystemPrompt(String schema, String objectContext) {
        return "你是能效体检系统的 Text2SQL 助手。只输出 JSON，不要输出 Markdown。\n" +
                "JSON 格式必须是：{\"sql\":\"SELECT ...\"}。\n" +
                "只能生成 MySQL 单条 SELECT 查询，禁止写入、删除、更新、DDL、多语句、注释、存储过程。\n" +
                businessModelPrompt() +
                objectContext +
                "只能使用以下表和字段：\n" + schema + "\n" +
                "所有包含 deleted 字段的表必须加 deleted = 0 过滤。\n" +
                "最多返回 50 行；如果用户问排名，请使用 ORDER BY 和 LIMIT。";
    }

    private String businessModelPrompt() {
        return "系统对象模型：\n" +
                "1. 客户 customer 是顶层档案。\n" +
                "2. 建筑 building 和企业 enterprise 都归属于客户：building.customer_id = customer.id，enterprise.customer_id = customer.id。\n" +
                "3. 建筑和企业统称为业务对象 object；object_type = 'building' 时使用 building_id，object_type = 'enterprise' 时使用 enterprise_id。\n" +
                "4. 设备 device 归属于某个建筑或企业：device.object_type = 'building' 且 device.building_id = building.id；device.object_type = 'enterprise' 且 device.enterprise_id = enterprise.id。\n" +
                "5. 测点 measure_point 归属于设备：measure_point.device_id = device.id。\n" +
                "6. 原始能耗 energy_data 归属于测点，同时冗余 object_type、building_id、enterprise_id，可用于对象维度过滤。\n" +
                "7. 日统计 energy_daily_stat 和月统计 energy_monthly_stat 直接按业务对象统计，不需要再从测点汇总。\n" +
                "8. 体检任务 check_task、能耗画像 energy_profile、诊断告警 diagnosis_alert、报告 report_record、项目建议 project_suggestion 都归属于建筑或企业对象。\n" +
                "9. 数据质量检查 data_quality_check 归属于建筑或企业；数据质量问题 data_quality_issue 可关联 measure_point。\n" +
                "10. 当用户问“某客户有哪些建筑/企业/对象/下级档案”时，必须先用 customer.name 匹配客户，再通过 customer_id 查询 building 和 enterprise，不要把客户名称误当成 building.name 或 enterprise.name 精确查询。\n" +
                "11. 当用户同时问企业或建筑时，用 UNION ALL 同时返回两类对象，并增加 object_type 字段标明“建筑”或“企业”。\n" +
                "12. 只有用户明确说客户、用户、业主、单位名下有哪些建筑或企业时，才优先按 customer.name 查询。\n" +
                "13. 当用户问某个具体对象的能耗、用电、用水、告警、画像、报告或项目建议，且名称包含楼、研发楼、馆、中心、B座、园区、工厂、公司等对象特征时，应优先按 building.name 或 enterprise.name 匹配对象，不要先按 customer.name 查询。\n" +
                "14. 查询对象名称时可使用 LIKE 模糊匹配提升容错性；需要对象名称时优先关联 building、enterprise、customer 表。\n";
    }

    private String answerSystemPrompt(String history, String question, String sql, List<Map<String, Object>> rows) {
        String data = writeJson(rows);
        return "你是能效顾问，请基于 SQL 查询结果回答用户问题。\n" +
                history +
                "用户问题：" + question + "\n" +
                "执行 SQL：" + sql + "\n" +
                "查询结果 JSON：" + (data == null ? "[]" : data) + "\n" +
                "要求：用中文 Markdown 回答，先给结论，再说明关键数据；如果结果为空，提示可能需要缩小或更换条件。";
    }

    private String extractSql(String content) {
        String cleaned = FENCE_PATTERN.matcher(content == null ? "" : content).replaceAll("").trim();
        try {
            Map<String, Object> json = JSON.readValue(cleaned, new TypeReference<Map<String, Object>>() {});
            return value(json.get("sql"));
        } catch (Exception ignored) {
            return cleaned;
        }
    }

    private String normalizeSql(String sql) {
        String cleaned = sql == null ? "" : sql.trim();
        if (cleaned.endsWith(";")) cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        return cleaned;
    }

    private void validateSql(String sql) {
        if (!StringUtils.hasText(sql)) {
            throw new IllegalArgumentException("AI 未能生成可执行查询，请换一种问法，例如：查询2026年6月用电量最高的10个建筑。");
        }
        String lowered = sql.toLowerCase(Locale.ROOT);
        if (lowered.contains(";") || lowered.contains("--") || lowered.contains("/*") || lowered.contains("*/")) {
            throw new IllegalArgumentException("出于安全原因，仅允许单条无注释 SELECT 查询。");
        }
        String padded = " " + lowered.replaceAll("\\s+", " ") + " ";
        List<String> blocked = Arrays.asList(" insert ", " update ", " delete ", " drop ", " alter ", " truncate ", " create ",
                " replace ", " call ", " grant ", " revoke ", " outfile ", " dumpfile ", " for update ", " sleep(", " benchmark(", " into ");
        if (blocked.stream().anyMatch(padded::contains)) {
            throw new IllegalArgumentException("出于安全原因，仅允许只读查询。");
        }
        try {
            Statement statement = CCJSqlParserUtil.parse(sql);
            if (!(statement instanceof Select)) {
                throw new IllegalArgumentException("出于安全原因，仅允许 SELECT 查询。");
            }
            TablesNamesFinder finder = new TablesNamesFinder() {
                @Override
                protected String extractTableName(Table table) {
                    return table.getFullyQualifiedName();
                }
            };
            List<String> tables = finder.getTableList(statement);
            for (String table : tables) {
                String normalized = table.replace("`", "").toLowerCase(Locale.ROOT);
                if (normalized.contains(".")) normalized = normalized.substring(normalized.lastIndexOf('.') + 1);
                if (!ALLOWED_TABLES.contains(normalized)) {
                    throw new IllegalArgumentException("查询包含未授权数据表：" + normalized);
                }
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("AI 生成的 SQL 无法通过安全校验，请换一种更明确的问法。");
        }
    }

    private String forceLimit(String sql) {
        String withoutLimit = LIMIT_PATTERN.matcher(sql).replaceAll("").trim();
        return withoutLimit + " LIMIT " + MAX_ROWS;
    }

    private List<Map<String, Object>> removeNullOnlyRows(List<Map<String, Object>> rows) {
        if (rows.size() != 1) return rows;
        Map<String, Object> row = rows.get(0);
        if (row.isEmpty()) return List.of();
        boolean allNull = row.values().stream().allMatch(value -> value == null || !StringUtils.hasText(String.valueOf(value)));
        return allNull ? List.of() : rows;
    }

    private Map<String, Object> normalizeRow(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            result.put(entry.getKey(), normalizeValue(entry.getValue()));
        }
        return result;
    }

    private Object normalizeValue(Object value) {
        if (value instanceof BigDecimal) return ((BigDecimal) value).stripTrailingZeros().toPlainString();
        if (value instanceof Timestamp) return ((Timestamp) value).toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        if (value instanceof Date) return ((Date) value).toLocalDate().toString();
        return value;
    }

    private Map<String, Object> reportResponse(String question, String answer, List<Map<String, Object>> sources, long elapsedMs) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("question", question);
        result.put("answer", StringUtils.hasText(answer) ? answer : EMPTY_ANSWER);
        result.put("basis", "generated_reports");
        result.put("sources", sources);
        result.put("columns", List.of());
        result.put("rows", List.of());
        result.put("rowCount", sources.size());
        result.put("limited", false);
        result.put("elapsedMs", elapsedMs);
        return result;
    }

    private String title(String question) {
        String text = question.replaceAll("\\s+", " ").trim();
        return text.length() > 40 ? text.substring(0, 40) : text;
    }

    private String writeJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private String normalize(String text) {
        return value(text).replaceAll("\\s+", "").toLowerCase();
    }

    private String value(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private long number(Object value) {
        if (value instanceof Number) return ((Number) value).longValue();
        if (value == null) return 0L;
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private static class SqlQueryResult {
        private final String sql;
        private final List<String> columns;
        private final List<Map<String, Object>> rows;
        private final boolean limited;
        private final String error;
        private final Map<String, Object> objectContext;

        private SqlQueryResult(String sql,
                               List<String> columns,
                               List<Map<String, Object>> rows,
                               boolean limited,
                               String error,
                               Map<String, Object> objectContext) {
            this.sql = sql;
            this.columns = columns;
            this.rows = rows;
            this.limited = limited;
            this.error = error;
            this.objectContext = objectContext;
        }
    }

    private static class ReportCandidate {
        private final Map<String, Object> row;
        private final int score;

        private ReportCandidate(Map<String, Object> row, int score) {
            this.row = row;
            this.score = score;
        }
    }
}
