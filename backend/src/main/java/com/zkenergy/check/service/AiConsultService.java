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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AiConsultService {
    private static final int MAX_ROWS = 50;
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

    public Map<String, Object> consult(Map<String, Object> body) {
        long started = System.currentTimeMillis();
        String question = text(body.get("question"));
        String domain = text(body.get("domain"));
        if (!StringUtils.hasText(question)) {
            throw new IllegalArgumentException("请输入需要分析的问题");
        }
        ensureConfigured();

        String schema = schemaPrompt(domain);
        String rawSql = callDeepSeek(sqlSystemPrompt(schema), question, true);
        String sql = normalizeSql(extractSql(rawSql));
        validateSql(sql);
        String limitedSql = forceLimit(sql);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(limitedSql).stream()
                .map(this::normalizeRow)
                .collect(Collectors.toList());
        List<String> columns = rows.isEmpty() ? List.of() : new ArrayList<>(rows.get(0).keySet());
        String answer = callDeepSeek(answerSystemPrompt(question, limitedSql, rows), "请基于查询结果生成简洁中文回答。", false);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("answer", StringUtils.hasText(answer) ? answer : "已完成查询，请查看下方结果。");
        result.put("sql", limitedSql);
        result.put("columns", columns);
        result.put("rows", rows);
        result.put("rowCount", rows.size());
        result.put("limited", true);
        result.put("elapsedMs", System.currentTimeMillis() - started);
        return result;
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

    private String sqlSystemPrompt(String schema) {
        return "你是能效体检系统的 Text2SQL 助手。只输出 JSON，不要输出 Markdown。\n" +
                "JSON 格式必须是：{\"sql\":\"SELECT ...\"}。\n" +
                "只能生成 MySQL 单条 SELECT 查询，禁止写入、删除、更新、DDL、多语句、注释、存储过程。\n" +
                "只能使用以下表和字段：\n" + schema + "\n" +
                "所有包含 deleted 字段的表必须加 deleted = 0 过滤。\n" +
                "如果需要对象名称，请优先关联 building、enterprise、customer 表。\n" +
                "最多返回 50 行；如果用户问排名，请使用 ORDER BY 和 LIMIT。";
    }

    private String answerSystemPrompt(String question, String sql, List<Map<String, Object>> rows) {
        String data;
        try {
            data = objectMapper.writeValueAsString(rows);
        } catch (Exception ex) {
            data = "[]";
        }
        return "你是能效顾问，请基于 SQL 查询结果回答用户问题。\n" +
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
