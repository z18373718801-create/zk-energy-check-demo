package com.zkenergy.check.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

@Service
public class SensitiveContentService {
    private static final int MAX_PATTERN_LENGTH = 500;
    private static final int MAX_SCAN_LENGTH = 12000;
    private final JdbcTemplate jdbcTemplate;
    private final BundledSensitiveLexicon bundledLexicon;

    public SensitiveContentService(JdbcTemplate jdbcTemplate, BundledSensitiveLexicon bundledLexicon) {
        this.jdbcTemplate = jdbcTemplate;
        this.bundledLexicon = bundledLexicon;
    }

    public ScanResult scan(String content, String contentType) {
        String text = content == null ? "" : content;
        if (text.length() > MAX_SCAN_LENGTH) {
            text = text.substring(0, MAX_SCAN_LENGTH);
        }
        List<Map<String, Object>> rules = jdbcTemplate.queryForList(
                "SELECT id, keyword_pattern, match_type, category, severity, action " +
                        "FROM sensitive_rule WHERE enabled = 1 AND deleted = 0 ORDER BY id");
        Set<String> categories = new LinkedHashSet<>();
        List<Long> ruleIds = new ArrayList<>();
        String strongestAction = "";
        String strongestSeverity = "";
        BundledSensitiveLexicon.MatchResult lexiconMatch = bundledLexicon.scan(text);
        categories.addAll(lexiconMatch.getCategories());
        int matchedRuleCount = lexiconMatch.getMatchCount();
        if (matchedRuleCount > 0) {
            strongestAction = "BLOCK";
            strongestSeverity = "HIGH";
        }
        for (Map<String, Object> rule : rules) {
            String pattern = value(rule.get("keyword_pattern"));
            String matchType = value(rule.get("match_type")).toUpperCase(Locale.ROOT);
            if (!matches(text, pattern, matchType)) continue;
            ruleIds.add(number(rule.get("id")));
            matchedRuleCount++;
            categories.add(value(rule.get("category")));
            String action = value(rule.get("action")).toUpperCase(Locale.ROOT);
            String severity = value(rule.get("severity")).toUpperCase(Locale.ROOT);
            if (rankAction(action) > rankAction(strongestAction)) strongestAction = action;
            if (rankSeverity(severity) > rankSeverity(strongestSeverity)) strongestSeverity = severity;
        }
        String status = matchedRuleCount == 0 ? "PASSED" : actionStatus(strongestAction);
        String result = matchedRuleCount == 0 ? "安全规则未命中" : "命中 " + matchedRuleCount + " 条安全规则（" + contentType + "）";
        return new ScanResult(status, result, ruleIds, new ArrayList<>(categories), strongestSeverity, strongestAction);
    }

    public void validateRule(String keywordPattern, String matchType, String action) {
        if (!StringUtils.hasText(keywordPattern) || keywordPattern.length() > MAX_PATTERN_LENGTH) {
            throw new IllegalArgumentException("规则内容不能为空且不能超过 " + MAX_PATTERN_LENGTH + " 个字符");
        }
        String type = value(matchType).toUpperCase(Locale.ROOT);
        if (!("EXACT".equals(type) || "CONTAINS".equals(type) || "REGEX".equals(type))) {
            throw new IllegalArgumentException("matchType 仅支持 EXACT、CONTAINS、REGEX");
        }
        String normalizedAction = value(action).toUpperCase(Locale.ROOT);
        if (!("BLOCK".equals(normalizedAction) || "REVIEW".equals(normalizedAction) || "MASK".equals(normalizedAction))) {
            throw new IllegalArgumentException("action 仅支持 BLOCK、REVIEW、MASK");
        }
        if ("REGEX".equals(type)) {
            if (keywordPattern.matches(".*(\\(.*[+*].*\\))[+*].*") || keywordPattern.matches(".*\\(.*\\+.*\\+.*\\).*")) {
                throw new IllegalArgumentException("正则规则包含高风险重复结构");
            }
            try {
                Pattern.compile(keywordPattern);
            } catch (PatternSyntaxException ex) {
                throw new IllegalArgumentException("正则规则无法编译");
            }
        }
    }

    public List<Map<String, Object>> rules(int page, int pageSize, String keyword, String category, String severity, String enabled) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(100, Math.max(1, pageSize));
        StringBuilder sql = new StringBuilder("SELECT id, keyword_pattern, match_type, category, severity, action, enabled, description, created_at, updated_at FROM sensitive_rule WHERE deleted = 0");
        List<Object> args = new ArrayList<>();
        appendRuleFilters(sql, args, keyword, category, severity, enabled);
        sql.append(" ORDER BY id DESC LIMIT ? OFFSET ?");
        args.add(safeSize); args.add((safePage - 1) * safeSize);
        return jdbcTemplate.queryForList(sql.toString(), args.toArray()).stream().map(this::camelize).collect(Collectors.toList());
    }

    public long ruleCount(String keyword, String category, String severity, String enabled) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM sensitive_rule WHERE deleted = 0");
        List<Object> args = new ArrayList<>();
        appendRuleFilters(sql, args, keyword, category, severity, enabled);
        Long count = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return count == null ? 0L : count;
    }

    public Map<String, Object> lexiconStatus() {
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("enabled", bundledLexicon.getTermCount() > 0);
        result.put("termCount", bundledLexicon.getTermCount());
        result.put("source", "konsheng/Sensitive-lexicon Vocabulary");
        result.put("revision", "d967c30b053fa40b06c5a0dddf0be493f2dfae46");
        result.put("minimumTermLength", "分类词库 2，聚合词库 3");
        return result;
    }

    private void appendRuleFilters(StringBuilder sql, List<Object> args, String keyword, String category, String severity, String enabled) {
        if (StringUtils.hasText(keyword)) { sql.append(" AND (keyword_pattern LIKE ? OR description LIKE ?)"); String like = "%" + keyword.trim() + "%"; args.add(like); args.add(like); }
        if (StringUtils.hasText(category)) { sql.append(" AND category = ?"); args.add(category.trim()); }
        if (StringUtils.hasText(severity)) { sql.append(" AND severity = ?"); args.add(severity.trim()); }
        if (StringUtils.hasText(enabled)) { sql.append(" AND enabled = ?"); args.add(Integer.parseInt(enabled)); }
    }

    public Map<String, Object> createRule(Map<String, Object> body, Long operatorId) {
        String pattern = value(body.get("keywordPattern"));
        String matchType = value(body.get("matchType"));
        String action = value(body.get("action"));
        validateRule(pattern, matchType, action);
        jdbcTemplate.update("INSERT INTO sensitive_rule (keyword_pattern, match_type, category, severity, action, enabled, description, created_by, updated_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                pattern, matchType.toUpperCase(Locale.ROOT), value(body.get("category")), valueOr(body.get("severity"), "MEDIUM"), action.toUpperCase(Locale.ROOT), bool(body.get("enabled"), true) ? 1 : 0, value(body.get("description")), operatorId, operatorId);
        return rule(jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class));
    }

    public Map<String, Object> updateRule(long id, Map<String, Object> body, Long operatorId) {
        String pattern = value(body.get("keywordPattern"));
        String matchType = value(body.get("matchType"));
        String action = value(body.get("action"));
        validateRule(pattern, matchType, action);
        jdbcTemplate.update("UPDATE sensitive_rule SET keyword_pattern = ?, match_type = ?, category = ?, severity = ?, action = ?, enabled = ?, description = ?, updated_by = ? WHERE id = ? AND deleted = 0",
                pattern, matchType.toUpperCase(Locale.ROOT), value(body.get("category")), valueOr(body.get("severity"), "MEDIUM"), action.toUpperCase(Locale.ROOT), bool(body.get("enabled"), true) ? 1 : 0, value(body.get("description")), operatorId, id);
        return rule(id);
    }

    public void deleteRule(long id, Long operatorId) {
        jdbcTemplate.update("UPDATE sensitive_rule SET deleted = 1, updated_by = ? WHERE id = ? AND deleted = 0", operatorId, id);
    }

    public void setRuleEnabled(long id, boolean enabled, Long operatorId) {
        jdbcTemplate.update("UPDATE sensitive_rule SET enabled = ?, updated_by = ? WHERE id = ? AND deleted = 0", enabled ? 1 : 0, operatorId, id);
    }

    private Map<String, Object> rule(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT id, keyword_pattern, match_type, category, severity, action, enabled, description, created_at, updated_at FROM sensitive_rule WHERE id = ? AND deleted = 0", id);
        return rows.isEmpty() ? Map.of() : camelize(rows.get(0));
    }

    private Map<String, Object> camelize(Map<String, Object> row) {
        java.util.LinkedHashMap<String, Object> result = new java.util.LinkedHashMap<>();
        row.forEach((key, value) -> {
            String[] parts = key.toLowerCase(Locale.ROOT).split("_");
            StringBuilder name = new StringBuilder(parts[0]);
            for (int i = 1; i < parts.length; i++) name.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
            result.put(name.toString(), value);
        });
        return result;
    }

    private boolean matches(String text, String pattern, String matchType) {
        if (!StringUtils.hasText(pattern)) return false;
        if ("EXACT".equals(matchType)) return text.trim().equalsIgnoreCase(pattern.trim());
        if ("CONTAINS".equals(matchType)) return text.toLowerCase(Locale.ROOT).contains(pattern.toLowerCase(Locale.ROOT));
        try { return Pattern.compile(pattern, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).find(); }
        catch (RuntimeException ex) { return false; }
    }

    private String actionStatus(String action) {
        if ("BLOCK".equals(action)) return "REJECTED";
        if ("REVIEW".equals(action) || "MASK".equals(action)) return "NEEDS_HUMAN_REVIEW";
        return "PASSED";
    }

    private int rankAction(String action) { return "BLOCK".equals(action) ? 3 : "REVIEW".equals(action) ? 2 : "MASK".equals(action) ? 1 : 0; }
    private int rankSeverity(String severity) { return "CRITICAL".equals(severity) ? 4 : "HIGH".equals(severity) ? 3 : "MEDIUM".equals(severity) ? 2 : "LOW".equals(severity) ? 1 : 0; }
    private boolean bool(Object value, boolean fallback) { return value == null ? fallback : Boolean.parseBoolean(String.valueOf(value)); }
    private String valueOr(Object value, String fallback) { return StringUtils.hasText(value(value)) ? value(value) : fallback; }
    private String value(Object value) { return value == null ? "" : String.valueOf(value); }
    private long number(Object value) { return value instanceof Number ? ((Number) value).longValue() : Long.parseLong(String.valueOf(value)); }

    public static final class ScanResult {
        private final String status;
        private final String result;
        private final List<Long> ruleIds;
        private final List<String> categories;
        private final String severity;
        private final String action;

        public ScanResult(String status, String result, List<Long> ruleIds, List<String> categories, String severity, String action) {
            this.status = status; this.result = result; this.ruleIds = ruleIds; this.categories = categories; this.severity = severity; this.action = action;
        }
        public String getStatus() { return status; }
        public String getResult() { return result; }
        public List<Long> getRuleIds() { return ruleIds; }
        public List<String> getCategories() { return categories; }
        public String getSeverity() { return severity; }
        public String getAction() { return action; }
    }
}
