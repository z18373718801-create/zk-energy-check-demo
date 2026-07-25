package com.zkenergy.check.service;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Map;

@Service
public class ReportAiService {
    private static final int MAX_QUESTION_LENGTH = 1000;
    private static final String EMPTY_REPORT_ANSWER = "当前报告中没有提供相关信息。";
    private static final String SYSTEM_PROMPT = "你是能效诊断报告助手。\n" +
            "你只能根据提供的当前报告内容回答问题。\n" +
            "不得使用外部知识补充报告中不存在的数据。\n" +
            "不得推测或编造数值、设备情况和结论。\n" +
            "如果报告中没有问题所需的信息，必须明确回答：\n" +
            "“当前报告中没有提供相关信息。”\n" +
            "回答时尽量指出依据来自报告的哪个章节。";

    private final ReportService reportService;
    private final AiClient aiClient;

    public ReportAiService(ReportService reportService, AiClient aiClient) {
        this.reportService = reportService;
        this.aiClient = aiClient;
    }

    public Map<String, Object> ask(long reportId, Map<String, Object> body) {
        reportService.getReport(reportId);
        String question = questionFrom(body);

        String context = reportService.buildReportContext(reportId, aiClient.maxContextLength());
        if (!StringUtils.hasText(context)) {
            return response(reportId, question, EMPTY_REPORT_ANSWER);
        }

        String userPrompt = "【当前报告内容】\n" + context + "\n\n【用户问题】\n" + question;
        return response(reportId, question, aiClient.chat(SYSTEM_PROMPT, userPrompt));
    }

    private String questionFrom(Map<String, Object> body) {
        if (body == null || !body.containsKey("question")) {
            throw new IllegalArgumentException("question 不能为空");
        }
        Object rawQuestion = body.get("question");
        if (!(rawQuestion instanceof String)) {
            throw new IllegalArgumentException("question 必须是字符串");
        }
        String question = ((String) rawQuestion).trim();
        if (!StringUtils.hasText(question)) {
            throw new IllegalArgumentException("question 不能为空");
        }
        if (question.length() > MAX_QUESTION_LENGTH) {
            throw new IllegalArgumentException("question 长度不能超过 " + MAX_QUESTION_LENGTH + " 个字符");
        }
        return question;
    }

    private Map<String, Object> response(long reportId, String question, String answer) {
        return Map.of(
                "reportId", reportId,
                "question", question,
                "answer", answer,
                "basis", "report_only"
        );
    }
}
