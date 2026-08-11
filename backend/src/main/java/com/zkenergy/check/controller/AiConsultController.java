package com.zkenergy.check.controller;

import com.zkenergy.check.service.AiClient;
import com.zkenergy.check.service.AiConsultService;
import com.zkenergy.check.service.AiSafetyService;
import com.zkenergy.check.service.PermissionService;
import com.zkenergy.check.service.SensitiveContentException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiConsultController {
    private static final Logger log = LoggerFactory.getLogger(AiConsultController.class);

    private final AiConsultService aiConsultService;
    private final PermissionService permissionService;
    private final AiSafetyService aiSafetyService;

    public AiConsultController(AiConsultService aiConsultService, PermissionService permissionService, AiSafetyService aiSafetyService) {
        this.aiConsultService = aiConsultService;
        this.permissionService = permissionService;
        this.aiSafetyService = aiSafetyService;
    }

    @GetMapping("/sessions")
    public List<Map<String, Object>> sessions(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return aiConsultService.sessions(username(authorization));
    }

    @PostMapping("/sessions")
    public Map<String, Object> createSession(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return aiConsultService.createSession(username(authorization));
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<Void> deleteSession(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                              @PathVariable long id) {
        aiConsultService.deleteSession(username(authorization), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/consult")
    public Map<String, Object> consult(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                       @RequestBody(required = false) Map<String, Object> body) {
        String currentUser = username(authorization);
        aiSafetyService.requireAgreement(currentUser);
        return aiConsultService.consult(currentUser, body);
    }

    @GetMapping("/agreement/status")
    public Map<String, Object> agreementStatus(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return aiSafetyService.agreementStatus(username(authorization));
    }

    @PostMapping("/agreement/accept")
    public Map<String, Object> acceptAgreement(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return aiSafetyService.acceptAgreement(username(authorization));
    }

    @PostMapping("/messages/{messageId}/feedback")
    public Map<String, Object> feedback(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                        @PathVariable long messageId,
                                        @RequestBody Map<String, Object> body) {
        return aiSafetyService.feedback(username(authorization), messageId,
                Long.parseLong(String.valueOf(body.getOrDefault("sessionId", "0"))),
                String.valueOf(body.getOrDefault("feedbackType", "")),
                String.valueOf(body.getOrDefault("feedbackContent", "")));
    }

    private String username(String authorization) {
        String username = permissionService.usernameFromToken(authorization);
        return username == null || username.isBlank() ? "anonymous" : username;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> badRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(AiSafetyService.AgreementRequiredException.class)
    public ResponseEntity<Map<String, Object>> agreementRequired(AiSafetyService.AgreementRequiredException ex) {
        return ResponseEntity.status(HttpStatus.PRECONDITION_REQUIRED).body(Map.of("code", "AGREEMENT_REQUIRED", "message", "请先同意用户协议和隐私政策"));
    }

    @ExceptionHandler(SensitiveContentException.class)
    public ResponseEntity<Map<String, Object>> sensitiveContent(SensitiveContentException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of(
                "code", ex.getCode(), "status", ex.getStatus(), "categories", ex.getCategories(), "message", ex.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> responseStatus(ResponseStatusException ex) {
        String message = ex.getReason() == null ? "请求处理失败" : ex.getReason();
        return ResponseEntity.status(ex.getStatus()).body(Map.of("message", message));
    }

    @ExceptionHandler(AiClient.AiServiceException.class)
    public ResponseEntity<Map<String, Object>> aiServiceUnavailable(AiClient.AiServiceException ex) {
        return ResponseEntity.status(ex.getStatus()).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> unknown(Exception ex) {
        log.warn("AI consult request failed type=unknown exception={}", ex.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "AI 咨询处理失败"));
    }
}
