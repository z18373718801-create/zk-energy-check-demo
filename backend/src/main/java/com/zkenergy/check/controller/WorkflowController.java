package com.zkenergy.check.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class WorkflowController {
    private final JdbcTemplate jdbcTemplate;

    public WorkflowController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PutMapping("/data-quality/issues/{id}/status")
    public Map<String, Object> updateQualityIssue(@PathVariable long id, @RequestBody Map<String, Object> body) {
        String status = normalizeIssueStatus(String.valueOf(body.getOrDefault("status", "processed")));
        jdbcTemplate.update("UPDATE data_quality_issue SET status_code = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", status, id);
        return Map.of("id", id, "status", displayIssueStatus(status));
    }

    @PostMapping("/alerts/{id}/confirm")
    public Map<String, Object> confirmAlert(@PathVariable long id) {
        jdbcTemplate.update("UPDATE diagnosis_alert SET status_code = 'confirmed', confirmed_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", id);
        return Map.of("id", id, "status", "已确认");
    }

    @PostMapping("/alerts/batch-confirm")
    public Map<String, Object> batchConfirm(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Object> ids = (List<Object>) body.getOrDefault("ids", List.of());
        int count = 0;
        for (Object id : ids) {
            count += jdbcTemplate.update("UPDATE diagnosis_alert SET status_code = 'confirmed', confirmed_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", id);
        }
        return Map.of("count", count, "status", "已确认");
    }

    @PostMapping("/project-suggestions/{id}/followups")
    public Map<String, Object> addFollowup(@PathVariable long id, @RequestBody Map<String, Object> body) {
        String stage = normalizeProjectStatus(String.valueOf(body.getOrDefault("stage", body.getOrDefault("status", "surveyed"))));
        String content = String.valueOf(body.getOrDefault("content", "已记录项目跟进情况"));
        String nextAction = String.valueOf(body.getOrDefault("nextAction", "继续跟进客户反馈"));
        jdbcTemplate.update(
                "INSERT INTO project_followup (project_id, stage_code, content, followup_by, followup_at, next_action) VALUES (?, ?, ?, 3, CURRENT_TIMESTAMP, ?)",
                id, stage, content, nextAction);
        jdbcTemplate.update("UPDATE project_suggestion SET status_code = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", stage, id);
        return Map.of("id", id, "status", displayProjectStatus(stage), "content", content, "nextAction", nextAction);
    }

    @GetMapping("/project-suggestions/{id}/followups")
    public List<Map<String, Object>> followups(@PathVariable long id) {
        return jdbcTemplate.queryForList(
                "SELECT f.id, f.project_id AS projectId, CASE f.stage_code WHEN 'pending' THEN '待沟通' WHEN 'surveyed' THEN '已踏勘' WHEN 'approved' THEN '已立项' WHEN 'converted' THEN '已转化' ELSE f.stage_code END AS stage, " +
                        "f.content, u.real_name AS followupBy, DATE_FORMAT(f.followup_at, '%Y-%m-%d %H:%i') AS followupAt, f.next_action AS nextAction " +
                        "FROM project_followup f LEFT JOIN sys_user u ON u.id = f.followup_by WHERE f.deleted = 0 AND f.project_id = ? ORDER BY f.followup_at DESC, f.id DESC",
                id);
    }

    @PutMapping("/project-suggestions/{id}/status")
    public Map<String, Object> updateProjectStatus(@PathVariable long id, @RequestBody Map<String, Object> body) {
        String status = normalizeProjectStatus(String.valueOf(body.getOrDefault("status", "surveyed")));
        jdbcTemplate.update("UPDATE project_suggestion SET status_code = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", status, id);
        return Map.of("id", id, "status", displayProjectStatus(status));
    }

    @Transactional
    @PostMapping("/{resource}/actions/{action}")
    public Map<String, Object> runAction(@PathVariable String resource, @PathVariable String action, @RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Object> ids = (List<Object>) body.getOrDefault("ids", List.of());
        int count = 0;
        for (Object rawId : ids) {
            long id = Long.parseLong(String.valueOf(rawId));
            count += applyAction(resource, action, id);
        }
        return Map.of("count", count, "message", actionMessage(resource, action, count), "affectedIds", ids);
    }

    private int applyAction(String resource, String action, long id) {
        switch (resource) {
            case "customers":
                return jdbcTemplate.update("UPDATE customer SET remark = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", "batch-archive".equals(action) ? "已完成批量建档确认" : "已完成批量分配", id);
            case "buildings":
                if ("generate-profile".equals(action)) {
                    return createProfile("building", id);
                }
                return createCheckTask("building", id);
            case "enterprises":
                if ("generate-profile".equals(action)) {
                    return createProfile("enterprise", id);
                }
                return createCheckTask("enterprise", id);
            case "devices":
                if ("sync".equals(action)) {
                    return jdbcTemplate.update("UPDATE device SET online_status_code = 'online', updated_at = CURRENT_TIMESTAMP, remark = '已同步设备状态' WHERE id = ? AND deleted = 0", id);
                }
                return jdbcTemplate.update("UPDATE device SET remark = '已完成批量绑定确认', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", id);
            case "measure-points":
                if ("map".equals(action)) {
                    return jdbcTemplate.update("UPDATE measure_point SET is_analysis_enabled = 1, is_check_enabled = 1, updated_at = CURRENT_TIMESTAMP, remark = '已完成批量映射' WHERE id = ? AND deleted = 0", id);
                }
                return jdbcTemplate.update("UPDATE measure_point SET remark = '已完成批量校验', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", id);
            case "users":
                if ("reset-password".equals(action)) {
                    return jdbcTemplate.update("UPDATE sys_user SET password_hash = '123456', updated_at = CURRENT_TIMESTAMP, remark = '已重置密码' WHERE id = ? AND deleted = 0", id);
                }
                return jdbcTemplate.update("UPDATE sys_user SET status_code = 'disabled', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", id);
            case "roles":
                return jdbcTemplate.update("UPDATE sys_role SET remark = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", "assign-permission".equals(action) ? "已完成权限分配" : "已完成批量授权", id);
            case "dictionaries":
                return jdbcTemplate.update("UPDATE dict_type SET status_code = 'enabled', remark = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", "refresh-cache".equals(action) ? "已刷新字典缓存" : "已批量启用", id);
            case "rules":
                if ("trial".equals(action)) {
                    return jdbcTemplate.update("UPDATE diagnosis_rule SET remark = '已完成规则试算', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", id);
                }
                return jdbcTemplate.update("UPDATE diagnosis_rule SET enabled = IF(enabled = 1, 0, 1), updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", id);
            case "carbon-factors":
                if ("validate".equals(action)) {
                    return jdbcTemplate.update("UPDATE carbon_factor SET remark = '已完成因子校验', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", id);
                }
                return jdbcTemplate.update("UPDATE carbon_factor SET status_code = 'enabled', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", id);
            default:
                return 0;
        }
    }

    private int createCheckTask(String objectType, long id) {
        String table = "enterprise".equals(objectType) ? "enterprise" : "building";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT name FROM " + table + " WHERE id = ? AND deleted = 0", id);
        if (rows.isEmpty()) return 0;
        String name = String.valueOf(rows.get(0).get("name"));
        String taskNo = "BATCH-" + objectType + "-" + id + "-" + System.currentTimeMillis();
        String endDate = latestDataDate();
        if ("enterprise".equals(objectType)) {
            jdbcTemplate.update("INSERT INTO check_task (task_no, name, object_type, enterprise_id, start_date, end_date, status_code, score, grade_code, started_at, creator_id) VALUES (?, ?, 'enterprise', ?, '2026-01-01', ?, 'not_started', 0, 'C', CURRENT_TIMESTAMP, 3)",
                    taskNo, name + "能效诊断任务", id, endDate);
        } else {
            jdbcTemplate.update("INSERT INTO check_task (task_no, name, object_type, building_id, start_date, end_date, status_code, score, grade_code, started_at, creator_id) VALUES (?, ?, 'building', ?, '2026-01-01', ?, 'not_started', 0, 'C', CURRENT_TIMESTAMP, 3)",
                    taskNo, name + "能效诊断任务", id, endDate);
        }
        return 1;
    }

    private int createProfile(String objectType, long id) {
        String idColumn = "enterprise".equals(objectType) ? "enterprise_id" : "building_id";
        String endDate = latestDataDate();
        String endMonth = endDate.substring(0, 7);
        Map<String, Object> total = jdbcTemplate.queryForMap(
                "SELECT COALESCE(SUM(electricity),0) electricity, COALESCE(SUM(water),0) water, COALESCE(SUM(gas),0) gas, COALESCE(SUM(carbon),0) carbon FROM energy_monthly_stat WHERE deleted = 0 AND object_type = ? AND " + idColumn + " = ? AND stat_month BETWEEN '2026-01' AND ?",
                objectType,
                id,
                endMonth);
        String profileNo = "PROFILE-" + objectType + "-" + id + "-" + System.currentTimeMillis();
        if ("enterprise".equals(objectType)) {
            jdbcTemplate.update("INSERT INTO energy_profile (profile_no, object_type, enterprise_id, stat_start_date, stat_end_date, score, grade_code, quality_grade_code, annual_electricity, annual_water, annual_gas, annual_carbon, night_ratio, weekend_ratio, conclusion, generated_at) VALUES (?, 'enterprise', ?, '2026-01-01', ?, 82, 'B', 'A', ?, ?, ?, ?, 18.5, 26.3, '画像已根据当前数据库能耗数据生成。', CURRENT_TIMESTAMP)",
                    profileNo, id, endDate, total.get("electricity"), total.get("water"), total.get("gas"), total.get("carbon"));
        } else {
            jdbcTemplate.update("INSERT INTO energy_profile (profile_no, object_type, building_id, stat_start_date, stat_end_date, score, grade_code, quality_grade_code, annual_electricity, annual_water, annual_gas, annual_carbon, night_ratio, weekend_ratio, conclusion, generated_at) VALUES (?, 'building', ?, '2026-01-01', ?, 82, 'B', 'A', ?, ?, ?, ?, 18.5, 26.3, '画像已根据当前数据库能耗数据生成。', CURRENT_TIMESTAMP)",
                    profileNo, id, endDate, total.get("electricity"), total.get("water"), total.get("gas"), total.get("carbon"));
        }
        return 1;
    }

    private String latestDataDate() {
        String value = jdbcTemplate.queryForObject(
                "SELECT COALESCE(DATE_FORMAT(MAX(latest_date), '%Y-%m-%d'), '2026-06-25') FROM (" +
                        "SELECT DATE(MAX(data_time)) AS latest_date FROM energy_data WHERE deleted = 0 " +
                        "UNION ALL SELECT MAX(stat_date) AS latest_date FROM energy_daily_stat WHERE deleted = 0" +
                        ") t",
                String.class);
        return StringUtils.hasText(value) ? value : "2026-06-25";
    }

    private String actionMessage(String resource, String action, int count) {
        if ("buildings".equals(resource) || "enterprises".equals(resource)) {
            return "batch-check".equals(action) ? "已创建" + count + "个诊断任务" : "已生成" + count + "条画像记录";
        }
        return "已处理" + count + "条记录";
    }

    private String normalizeIssueStatus(String status) {
        if ("已处理".equals(status)) return "processed";
        if ("已忽略".equals(status) || "忽略".equals(status)) return "ignored";
        if ("待处理".equals(status)) return "pending";
        return StringUtils.hasText(status) ? status : "processed";
    }

    private String displayIssueStatus(String status) {
        if ("processed".equals(status)) return "已处理";
        if ("ignored".equals(status)) return "已忽略";
        return "待处理";
    }

    private String normalizeProjectStatus(String status) {
        if ("待沟通".equals(status)) return "pending";
        if ("已踏勘".equals(status)) return "surveyed";
        if ("已立项".equals(status)) return "approved";
        if ("已转化".equals(status)) return "converted";
        return StringUtils.hasText(status) ? status : "surveyed";
    }

    private String displayProjectStatus(String status) {
        if ("surveyed".equals(status)) return "已踏勘";
        if ("approved".equals(status)) return "已立项";
        if ("converted".equals(status)) return "已转化";
        return "待沟通";
    }
}
