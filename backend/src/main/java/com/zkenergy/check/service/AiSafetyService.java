package com.zkenergy.check.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AiSafetyService {
    public static final String AGREEMENT_VERSION = "1.0";
    public static final String PRIVACY_VERSION = "1.0";
    private final JdbcTemplate jdbcTemplate;
    private final PermissionService permissionService;
    private final SensitiveContentService sensitiveContentService;

    public AiSafetyService(JdbcTemplate jdbcTemplate, PermissionService permissionService, SensitiveContentService sensitiveContentService) {
        this.jdbcTemplate = jdbcTemplate;
        this.permissionService = permissionService;
        this.sensitiveContentService = sensitiveContentService;
    }

    public Long userId(String username) { return permissionService.userIdFromUsername(username); }

    public Map<String, Object> agreementStatus(String username) {
        Long userId = userId(username);
        boolean accepted = userId != null && !jdbcTemplate.queryForList(
                "SELECT id FROM user_agreement_acceptance WHERE user_id = ? AND agreement_version = ? AND privacy_version = ? LIMIT 1",
                userId, AGREEMENT_VERSION, PRIVACY_VERSION).isEmpty();
        return Map.of("accepted", accepted, "agreementVersion", AGREEMENT_VERSION, "privacyVersion", PRIVACY_VERSION);
    }

    public Map<String, Object> acceptAgreement(String username) {
        Long userId = requiredUserId(username);
        jdbcTemplate.update("INSERT INTO user_agreement_acceptance (user_id, agreement_version, privacy_version) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE accepted_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP",
                userId, AGREEMENT_VERSION, PRIVACY_VERSION);
        return agreementStatus(username);
    }

    public void requireAgreement(String username) {
        if (!Boolean.TRUE.equals(agreementStatus(username).get("accepted"))) {
            throw new AgreementRequiredException();
        }
    }

    public long recordAudit(Long userId, long sessionId, Long userMessageId, Long assistantMessageId, String contentType,
                            String inputContent, String outputContent, SensitiveContentService.ScanResult scan,
                            String machineStatus, String humanStatus, String finalStatus) {
        String ruleIds = scan == null ? "" : scan.getRuleIds().stream().map(String::valueOf).collect(Collectors.joining(","));
        String categories = scan == null ? "" : String.join(",", scan.getCategories());
        String result = scan == null ? "" : scan.getResult();
        jdbcTemplate.update("INSERT INTO ai_content_audit (user_id, session_id, user_message_id, assistant_message_id, content_type, input_content, output_content, content_summary, matched_rule_ids, matched_categories, machine_review_status, machine_review_result, human_review_status, final_review_status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                userId, sessionId > 0 ? sessionId : null, userMessageId, assistantMessageId, contentType, inputContent, outputContent, result, ruleIds, categories,
                machineStatus, result, humanStatus, finalStatus);
        Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        appendHistory(id == null ? 0L : id, "MACHINE", null, null, finalStatus, result);
        return id == null ? 0L : id;
    }

    public void appendHistory(long auditId, String reviewType, Long reviewerId, String before, String after, String comment) {
        jdbcTemplate.update("INSERT INTO ai_content_review_history (audit_id, review_type, reviewer_user_id, before_status, after_status, comment) VALUES (?, ?, ?, ?, ?, ?)", auditId, reviewType, reviewerId, before, after, comment);
    }

    public List<Map<String, Object>> audits(int page, int pageSize, String status, String username, String contentType,
                                            String keyword, String startDate, String endDate) {
        int safePage = Math.max(1, page), safeSize = Math.min(100, Math.max(1, pageSize));
        StringBuilder sql = new StringBuilder("SELECT a.id, a.user_id, u.username, a.session_id, a.user_message_id, a.assistant_message_id, a.content_type, LEFT(COALESCE(NULLIF(a.input_content, ''), um.content, ''), 500) AS user_input, LEFT(COALESCE(NULLIF(a.output_content, ''), am.content, ''), 500) AS ai_output, CASE WHEN a.content_type = 'AI_OUTPUT' THEN COALESCE(NULLIF(a.content_summary, ''), LEFT(am.content, 200), LEFT(um.content, 200)) ELSE COALESCE(NULLIF(a.content_summary, ''), LEFT(um.content, 200), LEFT(am.content, 200)) END AS content_summary, a.matched_categories, a.machine_review_status, a.human_review_status, a.final_review_status, a.created_at, a.updated_at FROM ai_content_audit a JOIN sys_user u ON u.id = a.user_id LEFT JOIN ai_chat_message um ON um.id = a.user_message_id LEFT JOIN ai_chat_message am ON am.id = a.assistant_message_id WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        appendAuditFilters(sql, args, status, username, contentType, keyword, startDate, endDate);
        sql.append(" ORDER BY a.id DESC LIMIT ? OFFSET ?"); args.add(safeSize); args.add((safePage - 1) * safeSize);
        return jdbcTemplate.queryForList(sql.toString(), args.toArray()).stream().map(this::camelize).collect(Collectors.toList());
    }

    public long auditCount(String status, String username, String contentType, String keyword, String startDate, String endDate) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM ai_content_audit a JOIN sys_user u ON u.id = a.user_id LEFT JOIN ai_chat_message um ON um.id = a.user_message_id LEFT JOIN ai_chat_message am ON am.id = a.assistant_message_id WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        appendAuditFilters(sql, args, status, username, contentType, keyword, startDate, endDate);
        Long count = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return count == null ? 0L : count;
    }

    private void appendAuditFilters(StringBuilder sql, List<Object> args, String status, String username,
                                    String contentType, String keyword, String startDate, String endDate) {
        if (StringUtils.hasText(status)) {
            if ("NEEDS_HUMAN_REVIEW".equalsIgnoreCase(status)) {
                sql.append(" AND a.machine_review_status = ? AND a.final_review_status = 'PENDING'");
                args.add(status);
            } else {
                sql.append(" AND (a.machine_review_status = ? OR a.final_review_status = ? OR a.human_review_status = ?)");
                args.add(status); args.add(status); args.add(status);
            }
        }
        if (StringUtils.hasText(username)) { sql.append(" AND u.username LIKE ?"); args.add("%" + username.trim() + "%"); }
        if (StringUtils.hasText(contentType)) { sql.append(" AND a.content_type = ?"); args.add(contentType); }
        if (StringUtils.hasText(keyword)) {
            sql.append(" AND (u.username LIKE ? OR COALESCE(NULLIF(a.input_content, ''), um.content, '') LIKE ? OR COALESCE(NULLIF(a.output_content, ''), am.content, '') LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like); args.add(like); args.add(like);
        }
        if (StringUtils.hasText(startDate)) { sql.append(" AND a.created_at >= ?"); args.add(startDate.trim() + " 00:00:00"); }
        if (StringUtils.hasText(endDate)) { sql.append(" AND a.created_at < DATE_ADD(?, INTERVAL 1 DAY)"); args.add(endDate.trim() + " 00:00:00"); }
    }

    public Map<String, Object> auditDetail(long id) {
        List<Map<String, Object>> audits = jdbcTemplate.queryForList("SELECT a.*, u.username FROM ai_content_audit a JOIN sys_user u ON u.id = a.user_id WHERE a.id = ?", id);
        if (audits.isEmpty()) return Map.of();
        Map<String, Object> result = camelize(audits.get(0));
        if ((result.get("inputContent") == null || !StringUtils.hasText(String.valueOf(result.get("inputContent")))) && result.get("userMessageId") != null) {
            result.put("inputContent", messageContent(result.get("userMessageId")));
        }
        if ((result.get("outputContent") == null || !StringUtils.hasText(String.valueOf(result.get("outputContent")))) && result.get("assistantMessageId") != null) {
            result.put("outputContent", messageContent(result.get("assistantMessageId")));
        }
        result.put("history", jdbcTemplate.queryForList("SELECT h.*, u.username AS reviewer_username FROM ai_content_review_history h LEFT JOIN sys_user u ON u.id = h.reviewer_user_id WHERE h.audit_id = ? ORDER BY h.id", id).stream().map(this::camelize).collect(Collectors.toList()));
        result.put("feedback", jdbcTemplate.queryForList("SELECT f.*, u.username FROM ai_message_feedback f JOIN sys_user u ON u.id = f.user_id WHERE f.message_id = ? ORDER BY f.id DESC", result.get("assistantMessageId")).stream().map(this::camelize).collect(Collectors.toList()));
        return result;
    }

    public Map<String, Object> review(long id, String username, String reviewResult, String comment) {
        Long reviewerId = requiredUserId(username);
        String after = "PASSED".equalsIgnoreCase(reviewResult) ? "PASSED" : "REJECTED";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT human_review_status, final_review_status FROM ai_content_audit WHERE id = ?", id);
        if (rows.isEmpty()) throw new IllegalArgumentException("审核记录不存在");
        String before = String.valueOf(rows.get(0).get("final_review_status"));
        jdbcTemplate.update("UPDATE ai_content_audit SET human_review_status = ?, human_review_result = ?, reviewer_user_id = ?, review_comment = ?, final_review_status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                after, after, reviewerId, value(comment), after, id);
        appendHistory(id, "HUMAN", reviewerId, before, after, value(comment));
        return auditDetail(id);
    }

    public Map<String, Object> feedback(String username, long messageId, long sessionId, String type, String content) {
        Long userId = requiredUserId(username);
        if (!("HELPFUL".equalsIgnoreCase(type) || "NOT_HELPFUL".equalsIgnoreCase(type))) throw new IllegalArgumentException("反馈类型无效");
        Integer owned = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ai_chat_message m JOIN ai_chat_session s ON s.id = m.session_id WHERE m.id = ? AND m.session_id = ? AND s.username = ? AND m.role_code = 'assistant' AND m.deleted = 0 AND s.deleted = 0", Integer.class, messageId, sessionId, username);
        if (owned == null || owned == 0) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "无权反馈该消息");
        jdbcTemplate.update("INSERT INTO ai_message_feedback (user_id, session_id, message_id, feedback_type, feedback_content) VALUES (?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE feedback_type = VALUES(feedback_type), feedback_content = VALUES(feedback_content), updated_at = CURRENT_TIMESTAMP", userId, sessionId, messageId, type.toUpperCase(Locale.ROOT), value(content));
        return Map.of("messageId", messageId, "feedbackType", type.toUpperCase(Locale.ROOT), "feedbackContent", value(content));
    }

    public List<Map<String, Object>> feedbacks(int page, int pageSize, String type, String username) {
        int safePage = Math.max(1, page), safeSize = Math.min(100, Math.max(1, pageSize));
        StringBuilder sql = new StringBuilder("SELECT f.id, f.user_id, u.username, f.session_id, f.message_id, f.feedback_type, f.feedback_content, f.created_at, f.updated_at FROM ai_message_feedback f JOIN sys_user u ON u.id = f.user_id WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (StringUtils.hasText(type)) { sql.append(" AND f.feedback_type = ?"); args.add(type); }
        if (StringUtils.hasText(username)) { sql.append(" AND u.username LIKE ?"); args.add("%" + username.trim() + "%"); }
        sql.append(" ORDER BY f.id DESC LIMIT ? OFFSET ?"); args.add(safeSize); args.add((safePage - 1) * safeSize);
        return jdbcTemplate.queryForList(sql.toString(), args.toArray()).stream().map(this::camelize).collect(Collectors.toList());
    }

    public long feedbackCount(String type, String username) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM ai_message_feedback f JOIN sys_user u ON u.id = f.user_id WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (StringUtils.hasText(type)) { sql.append(" AND f.feedback_type = ?"); args.add(type); }
        if (StringUtils.hasText(username)) { sql.append(" AND u.username LIKE ?"); args.add("%" + username.trim() + "%"); }
        Long count = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return count == null ? 0L : count;
    }

    private Long requiredUserId(String username) {
        Long id = userId(username);
        if (id == null) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED, "用户身份无效");
        return id;
    }

    private Map<String, Object> camelize(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        row.forEach((key, value) -> {
            String[] parts = key.toLowerCase(Locale.ROOT).split("_");
            StringBuilder name = new StringBuilder(parts[0]);
            for (int i = 1; i < parts.length; i++) name.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
            result.put(name.toString(), value);
        });
        return result;
    }

    private String value(Object value) { return value == null ? "" : String.valueOf(value); }

    private String messageContent(Object messageId) {
        List<String> contents = jdbcTemplate.queryForList("SELECT content FROM ai_chat_message WHERE id = ? LIMIT 1", String.class, messageId);
        return contents.isEmpty() ? "" : contents.get(0);
    }

    public static class AgreementRequiredException extends RuntimeException { }
}
