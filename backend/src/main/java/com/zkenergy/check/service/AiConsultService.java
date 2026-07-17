package com.zkenergy.check.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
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
    private static final int MAX_ROWS = 50;
    private static final int HISTORY_MESSAGE_LIMIT = 10;
    private static final int HISTORY_CONTENT_LIMIT = 800;
    private static final Set<String> ALLOWED_TABLES = new LinkedHashSet<>(Arrays.asList(
            "customer", "building", "enterprise", "device", "measure_point",
            "energy_data", "energy_daily_stat", "energy_monthly_stat", "energy_profile",
            "data_quality_check", "data_quality_issue", "check_task", "diagnosis_alert",
            "report_record", "project_suggestion"
    ));
    private static final Map<String, List<String>> DOMAIN_TABLES = Map.of(
            "customer", Arrays.asList("customer", "building", "enterprise", "device", "measure_point", "energy_daily_stat", "energy_monthly_stat"),
            "building", Arrays.asList("customer", "building", "device", "measure_point", "energy_daily_stat", "energy_monthly_stat", "energy_profile", "diagnosis_alert", "project_suggestion"),
            "enterprise", Arrays.asList("customer", "enterprise", "device", "measure_point", "energy_daily_stat", "energy_monthly_stat", "energy_profile", "diagnosis_alert", "project_suggestion"),
            "check_task", Arrays.asList("check_task", "data_quality_check", "data_quality_issue", "diagnosis_alert", "report_record", "project_suggestion")
    );
    private static final Pattern LIMIT_PATTERN = Pattern.compile("\\s+limit\\s+\\d+(\\s*,\\s*\\d+|\\s+offset\\s+\\d+)?\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FENCE_PATTERN = Pattern.compile("```(?:sql|json)?\\s*|```", Pattern.CASE_INSENSITIVE);

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate = new RestTemplate();
    private final String apiKey;
    private final String baseUrl;
    private final String model;

    public AiConsultService(JdbcTemplate jdbcTemplate,
                            ObjectMapper objectMapper,
                            @Value("${deepseek.api-key:}") String apiKey,
                            @Value("${deepseek.base-url:https://api.deepseek.com}") String baseUrl,
                            @Value("${deepseek.model:deepseek-v4-flash}") String model) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.baseUrl = trimSlash(baseUrl);
        this.model = StringUtils.hasText(model) ? model : "deepseek-v4-flash";
    }

    public List<Map<String, Object>> sessions(String username) {
        List<Map<String, Object>> sessions = jdbcTemplate.queryForList(
                "SELECT id, title, created_at, updated_at FROM ai_chat_session " +
                        "WHERE username = ? AND deleted = 0 ORDER BY updated_at DESC, id DESC LIMIT 50",
                username).stream().map(this::sessionMap).collect(Collectors.toList());
        for (Map<String, Object> session : sessions) {
            session.put("messages", messages(Long.parseLong(String.valueOf(session.get("id")))));
        }
        return sessions;
    }

    public Map<String, Object> createSession(String username) {
        jdbcTemplate.update("INSERT INTO ai_chat_session (username, title) VALUES (?, '新会话')", username);
        Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return session(id == null ? 0L : id, username);
    }

    public void deleteSession(String username, long sessionId) {
        jdbcTemplate.update("UPDATE ai_chat_message SET deleted = 1 WHERE session_id = ?", sessionId);
        jdbcTemplate.update("UPDATE ai_chat_session SET deleted = 1, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND username = ?",
                sessionId, username);
    }

    public Map<String, Object> consult(String username, Map<String, Object> body) {
        long started = System.currentTimeMillis();
        String question = text(body.get("question"));
        String domain = text(body.get("domain"));
        if (!StringUtils.hasText(question)) {
            throw new IllegalArgumentException("请输入需要分析的问题");
        }
        ensureConfigured();

        long sessionId = resolveSession(username, body.get("sessionId"));
        String history = conversationHistoryPrompt(sessionId);
        Map<String, Object> objectContext = classifyObjectContext(history, question);
        String objectContextPrompt = objectContextPrompt(objectContext);
        String schema = schemaPrompt(domain);
        String rawSql = callDeepSeek(sqlSystemPrompt(schema, objectContextPrompt), sqlUserPrompt(history, question), true);
        String sql = normalizeSql(extractSql(rawSql));
        validateSql(sql);
        String limitedSql = forceLimit(sql);
        List<Map<String, Object>> rows = removeNullOnlyRows(jdbcTemplate.queryForList(limitedSql).stream()
                .map(this::normalizeRow)
                .collect(Collectors.toList()));
        List<String> columns = rows.isEmpty() ? List.of() : new ArrayList<>(rows.get(0).keySet());
        String answer = callDeepSeek(answerSystemPrompt(history, question, limitedSql, rows), "请基于查询结果生成简洁中文回答。", false);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("answer", StringUtils.hasText(answer) ? answer : "已完成查询，请查看下方结果。");
        result.put("sql", limitedSql);
        result.put("columns", columns);
        result.put("rows", rows);
        result.put("rowCount", rows.size());
        result.put("limited", true);
        result.put("elapsedMs", System.currentTimeMillis() - started);
        result.put("objectContext", objectContext);
        long userMessageId = insertMessage(sessionId, "user", question, null);
        long assistantMessageId = insertMessage(sessionId, "assistant", String.valueOf(result.get("answer")), result);
        String title = title(question);
        jdbcTemplate.update("UPDATE ai_chat_session SET title = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND username = ?",
                title, sessionId, username);
        result.put("sessionId", String.valueOf(sessionId));
        result.put("title", title);
        result.put("userMessageId", String.valueOf(userMessageId));
        result.put("assistantMessageId", String.valueOf(assistantMessageId));
        return result;
    }

    private long resolveSession(String username, Object value) {
        long id = number(value);
        if (id > 0) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM ai_chat_session WHERE id = ? AND username = ? AND deleted = 0",
                    Integer.class,
                    id,
                    username);
            if (count != null && count > 0) {
                return id;
            }
        }
        Map<String, Object> session = createSession(username);
        return Long.parseLong(String.valueOf(session.get("id")));
    }

    private long insertMessage(long sessionId, String role, String content, Object result) {
        jdbcTemplate.update("INSERT INTO ai_chat_message (session_id, role_code, content, result_json) VALUES (?, ?, ?, ?)",
                sessionId, role, content, result == null ? null : writeJson(result));
        Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return id == null ? 0L : id;
    }

    private Map<String, Object> session(long id, String username) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, title, created_at, updated_at FROM ai_chat_session WHERE id = ? AND username = ? AND deleted = 0",
                id,
                username);
        if (rows.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> session = sessionMap(rows.get(0));
        session.put("messages", messages(id));
        return session;
    }

    private Map<String, Object> sessionMap(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(row.get("id")));
        result.put("title", row.get("title"));
        result.put("createdAt", normalizeValue(row.get("created_at")));
        result.put("updatedAt", normalizeValue(row.get("updated_at")));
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
        result.put("role", row.get("role_code"));
        result.put("content", row.get("content"));
        result.put("loading", false);
        result.put("tablePage", 1);
        result.put("createdAt", normalizeValue(row.get("created_at")));
        String resultJson = text(row.get("result_json"));
        if (StringUtils.hasText(resultJson)) {
            try {
                result.put("result", objectMapper.readValue(resultJson, new TypeReference<Map<String, Object>>() {}));
            } catch (Exception ignored) {
                // Keep the message visible even if historical result JSON is malformed.
            }
        }
        return result;
    }

    private String conversationHistoryPrompt(long sessionId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT role_code, content FROM (" +
                        "SELECT id, role_code, content, created_at FROM ai_chat_message " +
                        "WHERE session_id = ? AND deleted = 0 ORDER BY created_at DESC, id DESC LIMIT ?" +
                        ") recent ORDER BY created_at, id",
                sessionId,
                HISTORY_MESSAGE_LIMIT);
        if (rows.isEmpty()) {
            return "历史对话：无。\n";
        }
        StringBuilder builder = new StringBuilder("历史对话（仅用于理解代词、追问、省略条件和上下文约束；当前问题优先）：\n");
        for (Map<String, Object> row : rows) {
            String role = "assistant".equals(text(row.get("role_code"))) ? "助手" : "用户";
            builder.append(role).append("：").append(truncate(text(row.get("content")), HISTORY_CONTENT_LIMIT)).append("\n");
        }
        return builder.toString();
    }

    private String sqlUserPrompt(String history, String question) {
        return history +
                "请根据历史对话理解当前问题中的“这个、它、上述、继续、这些”等引用，但只为当前用户问题生成一条 SQL。\n" +
                "当前用户问题：" + question;
    }

    private Map<String, Object> classifyObjectContext(String history, String question) {
        String raw = callDeepSeek(objectClassifierSystemPrompt(), history + "当前用户问题：" + question, true);
        Map<String, Object> context = parseJsonMap(raw);
        String objectName = text(context.get("objectName"));
        context.put("objectName", objectName);
        context.put("objectType", normalizeObjectType(text(context.get("objectType"))));
        context.put("intent", text(context.get("intent")));
        context.put("metric", text(context.get("metric")));
        context.put("timeRange", text(context.get("timeRange")));
        context.put("confidence", text(context.get("confidence")));
        context.put("reason", text(context.get("reason")));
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
            return objectMapper.readValue(cleaned, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ignored) {
            return new LinkedHashMap<>();
        }
    }

    private String normalizeObjectType(String value) {
        Set<String> allowed = Set.of("customer", "building", "enterprise", "device", "measure_point", "check_task", "unknown");
        return allowed.contains(value) ? value : "unknown";
    }

    private List<Map<String, Object>> objectNameCandidates(String objectName) {
        if (!StringUtils.hasText(objectName)) {
            return List.of();
        }
        String pattern = "%" + escapeLike(objectName) + "%";
        List<Map<String, Object>> candidates = new ArrayList<>();
        candidates.addAll(candidateRows("customer", "SELECT 'customer' AS object_type, id, name FROM customer WHERE deleted = 0 AND name LIKE ? ESCAPE '\\\\' ORDER BY id LIMIT 5", pattern));
        candidates.addAll(candidateRows("building", "SELECT 'building' AS object_type, id, name FROM building WHERE deleted = 0 AND name LIKE ? ESCAPE '\\\\' ORDER BY id LIMIT 5", pattern));
        candidates.addAll(candidateRows("enterprise", "SELECT 'enterprise' AS object_type, id, name FROM enterprise WHERE deleted = 0 AND name LIKE ? ESCAPE '\\\\' ORDER BY id LIMIT 5", pattern));
        candidates.addAll(candidateRows("device", "SELECT 'device' AS object_type, id, name FROM device WHERE deleted = 0 AND name LIKE ? ESCAPE '\\\\' ORDER BY id LIMIT 5", pattern));
        candidates.addAll(candidateRows("measure_point", "SELECT 'measure_point' AS object_type, id, name FROM measure_point WHERE deleted = 0 AND name LIKE ? ESCAPE '\\\\' ORDER BY id LIMIT 5", pattern));
        return candidates;
    }

    private List<Map<String, Object>> candidateRows(String type, String sql, String pattern) {
        return jdbcTemplate.queryForList(sql, pattern).stream()
                .map(this::normalizeRow)
                .collect(Collectors.toList());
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

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return null;
        }
    }

    private List<Map<String, Object>> removeNullOnlyRows(List<Map<String, Object>> rows) {
        if (rows.size() != 1) {
            return rows;
        }
        Map<String, Object> row = rows.get(0);
        if (row.isEmpty()) {
            return List.of();
        }
        boolean allNull = row.values().stream().allMatch(value -> value == null || !StringUtils.hasText(String.valueOf(value)));
        return allNull ? List.of() : rows;
    }

    private long number(Object value) {
        try {
            return value == null ? 0L : Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private String title(String question) {
        String compact = question.replaceAll("\\s+", " ").trim();
        return compact.length() > 40 ? compact.substring(0, 40) : compact;
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value == null ? "" : value;
        }
        return value.substring(0, maxLength) + "...";
    }

    private void ensureConfigured() {
        if (!StringUtils.hasText(apiKey)) {
            throw new IllegalStateException("DeepSeek API Key 未配置，请设置环境变量 DEEPSEEK_API_KEY 后重启后端。");
        }
    }

    private String schemaPrompt(String domain) {
        Set<String> tables = new LinkedHashSet<>();
        if (DOMAIN_TABLES.containsKey(domain)) {
            tables.addAll(DOMAIN_TABLES.get(domain));
        } else {
            tables.addAll(ALLOWED_TABLES);
        }
        List<Map<String, Object>> columns = jdbcTemplate.queryForList(
                "SELECT TABLE_NAME, COLUMN_NAME, DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS " +
                        "WHERE TABLE_SCHEMA = DATABASE() ORDER BY TABLE_NAME, ORDINAL_POSITION");
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> column : columns) {
            String table = text(column.get("TABLE_NAME"));
            if (!tables.contains(table)) {
                continue;
            }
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
                "4. 设备 device 归属于某个建筑或企业：device.object_type = 'building' 且 device.building_id = building.id；" +
                "device.object_type = 'enterprise' 且 device.enterprise_id = enterprise.id。\n" +
                "5. 测点 measure_point 归属于设备：measure_point.device_id = device.id。\n" +
                "6. 原始能耗 energy_data 归属于测点，同时冗余 object_type、building_id、enterprise_id，可用于对象维度过滤。\n" +
                "7. 日统计 energy_daily_stat 和月统计 energy_monthly_stat 直接按业务对象统计，不需要再从测点汇总。\n" +
                "8. 体检任务 check_task、能耗画像 energy_profile、诊断告警 diagnosis_alert、报告 report_record、项目建议 project_suggestion 都归属于建筑或企业对象。\n" +
                "9. 数据质量检查 data_quality_check 归属于建筑或企业；数据质量问题 data_quality_issue 可关联 measure_point。\n" +
                "10. 当用户问“某客户有哪些建筑/企业/对象/下级档案”时，必须先用 customer.name 匹配客户，再通过 customer_id 查询 building 和 enterprise，" +
                "不要把客户名称误当成 building.name 或 enterprise.name 精确查询。\n" +
                "11. 当用户同时问企业或建筑时，用 UNION ALL 同时返回两类对象，并增加 object_type 字段标明“建筑”或“企业”。\n" +
                "12. 只有用户明确说客户、用户、业主、单位名下有哪些建筑或企业时，才优先按 customer.name 查询。\n" +
                "13. 当用户问某个具体对象的能耗、用电、用水、告警、画像、报告或项目建议，且名称包含楼、研发楼、馆、中心、B座、园区、工厂、公司等对象特征时，" +
                "应优先按 building.name 或 enterprise.name 匹配对象，不要先按 customer.name 查询。\n" +
                "14. 查询对象名称时可使用 LIKE 模糊匹配提升容错性；需要对象名称时优先关联 building、enterprise、customer 表。\n";
    }

    private String answerSystemPrompt(String history, String question, String sql, List<Map<String, Object>> rows) {
        String data;
        try {
            data = objectMapper.writeValueAsString(rows);
        } catch (Exception ex) {
            data = "[]";
        }
        return "你是能效顾问，请基于 SQL 查询结果回答用户问题。\n" +
                history +
                "用户问题：" + question + "\n" +
                "执行 SQL：" + sql + "\n" +
                "查询结果 JSON：" + data + "\n" +
                "要求：用中文回答，先给结论，再说明关键数据；如果结果为空，提示可能需要缩小或更换条件。";
    }

    private String callDeepSeek(String systemPrompt, String userPrompt, boolean jsonMode) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("stream", false);
        payload.put("thinking", Map.of("type", "disabled"));
        if (jsonMode) {
            payload.put("response_format", Map.of("type", "json_object"));
        }
        payload.put("messages", Arrays.asList(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(
                    baseUrl + "/chat/completions",
                    new HttpEntity<>(payload, headers),
                    Map.class);
            return extractContent(response);
        } catch (RestClientException ex) {
            throw new IllegalStateException("DeepSeek 服务暂时不可用，请稍后重试。");
        }
    }

    @SuppressWarnings("unchecked")
    private String extractContent(Map<String, Object> response) {
        if (response == null) {
            return "";
        }
        Object choicesValue = response.get("choices");
        if (!(choicesValue instanceof List) || ((List<?>) choicesValue).isEmpty()) {
            return "";
        }
        Object choice = ((List<?>) choicesValue).get(0);
        if (!(choice instanceof Map)) {
            return "";
        }
        Object message = ((Map<String, Object>) choice).get("message");
        if (!(message instanceof Map)) {
            return "";
        }
        return text(((Map<String, Object>) message).get("content"));
    }

    private String extractSql(String content) {
        String cleaned = FENCE_PATTERN.matcher(content == null ? "" : content).replaceAll("").trim();
        try {
            Map<String, Object> json = objectMapper.readValue(cleaned, new TypeReference<Map<String, Object>>() {});
            return text(json.get("sql"));
        } catch (Exception ignored) {
            return cleaned;
        }
    }

    private String normalizeSql(String sql) {
        String cleaned = sql == null ? "" : sql.trim();
        if (cleaned.endsWith(";")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }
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
        List<String> blocked = Arrays.asList(
                " insert ", " update ", " delete ", " drop ", " alter ", " truncate ", " create ",
                " replace ", " call ", " grant ", " revoke ", " outfile ", " dumpfile ", " for update ",
                " sleep(", " benchmark(", " into "
        );
        String padded = " " + lowered.replaceAll("\\s+", " ") + " ";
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
                if (normalized.contains(".")) {
                    normalized = normalized.substring(normalized.lastIndexOf('.') + 1);
                }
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

    private Map<String, Object> normalizeRow(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            result.put(entry.getKey(), normalizeValue(entry.getValue()));
        }
        return result;
    }

    private Object normalizeValue(Object value) {
        if (value instanceof BigDecimal) {
            return ((BigDecimal) value).stripTrailingZeros().toPlainString();
        }
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
        if (value instanceof Date) {
            return ((Date) value).toLocalDate().toString();
        }
        return value;
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String trimSlash(String value) {
        String text = StringUtils.hasText(value) ? value.trim() : "https://api.deepseek.com";
        return text.endsWith("/") ? text.substring(0, text.length() - 1) : text;
    }
}
