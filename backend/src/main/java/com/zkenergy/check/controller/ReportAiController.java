package com.zkenergy.check.controller;

import com.zkenergy.check.service.AiClient;
import com.zkenergy.check.service.ReportAiService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/reports")
public class ReportAiController {
    private static final Logger log = LoggerFactory.getLogger(ReportAiController.class);

    private final ReportAiService reportAiService;

    public ReportAiController(ReportAiService reportAiService) {
        this.reportAiService = reportAiService;
    }

    @PostMapping("/{reportId}/ask")
    public Map<String, Object> ask(@PathVariable long reportId, @RequestBody(required = false) Map<String, Object> body) {
        return reportAiService.ask(reportId, body);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> badRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", ex.getMessage()));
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
        log.warn("Report AI request failed type=unknown exception={}", ex.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "报告 AI 问答处理失败"));
    }
}
