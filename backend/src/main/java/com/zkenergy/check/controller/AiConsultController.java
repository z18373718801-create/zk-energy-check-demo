package com.zkenergy.check.controller;

import com.zkenergy.check.service.AiConsultService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiConsultController {
    private final AiConsultService aiConsultService;

    public AiConsultController(AiConsultService aiConsultService) {
        this.aiConsultService = aiConsultService;
    }

    @PostMapping("/consult")
    public ResponseEntity<?> consult(@RequestBody Map<String, Object> body) {
        try {
            return ResponseEntity.ok(aiConsultService.consult(body));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(503).body(Map.of("message", ex.getMessage()));
        }
    }
}
