package com.zkenergy.check.controller;

import com.zkenergy.check.service.AiConsultService;
import com.zkenergy.check.service.PermissionService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiConsultController {
    private final AiConsultService aiConsultService;
    private final PermissionService permissionService;

    public AiConsultController(AiConsultService aiConsultService, PermissionService permissionService) {
        this.aiConsultService = aiConsultService;
        this.permissionService = permissionService;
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
    public ResponseEntity<?> consult(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                     @RequestBody Map<String, Object> body) {
        try {
            return ResponseEntity.ok(aiConsultService.consult(username(authorization), body));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(503).body(Map.of("message", ex.getMessage()));
        }
    }

    private String username(String authorization) {
        String username = permissionService.usernameFromToken(authorization);
        return username == null || username.isBlank() ? "anonymous" : username;
    }
}
