package com.zkenergy.check.controller;

import com.zkenergy.check.service.AiSafetyService;
import com.zkenergy.check.service.PermissionService;
import com.zkenergy.check.service.SensitiveContentService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/ai")
public class AiAdminController {
    private final AiSafetyService aiSafetyService;
    private final SensitiveContentService sensitiveContentService;
    private final PermissionService permissionService;

    public AiAdminController(AiSafetyService aiSafetyService, SensitiveContentService sensitiveContentService, PermissionService permissionService) {
        this.aiSafetyService = aiSafetyService;
        this.sensitiveContentService = sensitiveContentService;
        this.permissionService = permissionService;
    }

    @GetMapping("/logs")
    public Map<String, Object> logs(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                                    @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int pageSize,
                                    @RequestParam(required = false) String status,
                                    @RequestParam(required = false) String username,
                                    @RequestParam(required = false) String contentType,
                                    @RequestParam(required = false) String keyword,
                                    @RequestParam(required = false) String startDate,
                                    @RequestParam(required = false) String endDate) {
        require(authorization, "ai:audit:view");
        return page(aiSafetyService.audits(page, pageSize, status, username, contentType, keyword, startDate, endDate), aiSafetyService.auditCount(status, username, contentType, keyword, startDate, endDate), page, pageSize);
    }

    @GetMapping("/audits")
    public Map<String, Object> audits(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "20") int pageSize,
                                      @RequestParam(required = false) String status) {
        require(authorization, "ai:audit:view");
        return page(aiSafetyService.audits(page, pageSize, status, null, null, null, null, null), aiSafetyService.auditCount(status, null, null, null, null, null), page, pageSize);
    }

    @GetMapping("/audits/{id}")
    public Map<String, Object> auditDetail(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @PathVariable long id) {
        require(authorization, "ai:audit:view");
        return aiSafetyService.auditDetail(id);
    }

    @PostMapping("/audits/{id}/review")
    public Map<String, Object> review(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                                      @PathVariable long id,
                                      @RequestBody Map<String, Object> body) {
        require(authorization, "ai:audit:review");
        return aiSafetyService.review(id, username(authorization), String.valueOf(body.getOrDefault("reviewResult", "")), String.valueOf(body.getOrDefault("comment", "")));
    }

    @GetMapping("/sensitive-rules")
    public Map<String, Object> rules(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                                     @RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "20") int pageSize,
                                     @RequestParam(required = false) String keyword,
                                     @RequestParam(required = false) String category,
                                     @RequestParam(required = false) String severity,
                                     @RequestParam(required = false) String enabled) {
        require(authorization, "ai:sensitive:view");
        return page(sensitiveContentService.rules(page, pageSize, keyword, category, severity, enabled), sensitiveContentService.ruleCount(keyword, category, severity, enabled), page, pageSize);
    }

    @GetMapping("/sensitive-lexicon/status")
    public Map<String, Object> lexiconStatus(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        require(authorization, "ai:sensitive:view");
        return sensitiveContentService.lexiconStatus();
    }

    @PostMapping("/sensitive-rules")
    public Map<String, Object> createRule(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @RequestBody Map<String, Object> body) {
        require(authorization, "ai:sensitive:manage");
        return sensitiveContentService.createRule(body, permissionService.userIdFromToken(authorization));
    }

    @PutMapping("/sensitive-rules/{id}")
    public Map<String, Object> updateRule(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @PathVariable long id, @RequestBody Map<String, Object> body) {
        require(authorization, "ai:sensitive:manage");
        return sensitiveContentService.updateRule(id, body, permissionService.userIdFromToken(authorization));
    }

    @DeleteMapping("/sensitive-rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRule(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @PathVariable long id) {
        require(authorization, "ai:sensitive:manage");
        sensitiveContentService.deleteRule(id, permissionService.userIdFromToken(authorization));
    }

    @PostMapping("/sensitive-rules/{id}/enabled")
    public Map<String, Object> setRuleEnabled(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @PathVariable long id, @RequestBody Map<String, Object> body) {
        require(authorization, "ai:sensitive:manage");
        boolean enabled = Boolean.parseBoolean(String.valueOf(body.getOrDefault("enabled", true)));
        sensitiveContentService.setRuleEnabled(id, enabled, permissionService.userIdFromToken(authorization));
        return Map.of("id", id, "enabled", enabled);
    }

    @GetMapping("/feedback")
    public Map<String, Object> feedback(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "20") int pageSize,
                                         @RequestParam(required = false) String type,
                                         @RequestParam(required = false) String username) {
        require(authorization, "ai:feedback:view");
        return page(aiSafetyService.feedbacks(page, pageSize, type, username), aiSafetyService.feedbackCount(type, username), page, pageSize);
    }

    private void require(String authorization, String permission) {
        if (!permissionService.hasPermission(authorization, permission)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问 AI 管理功能");
    }

    private String username(String authorization) { return permissionService.usernameFromToken(authorization); }

    private Map<String, Object> page(Object records, long total, int page, int pageSize) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", records);
        result.put("total", total);
        result.put("page", Math.max(1, page));
        result.put("pageSize", Math.min(100, Math.max(1, pageSize)));
        return result;
    }
}
