package com.zkenergy.check.service;

import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Service
public class AiClient {
    private static final Logger log = LoggerFactory.getLogger(AiClient.class);
    private static final String AI_UNAVAILABLE_MESSAGE = "AI 服务暂不可用，请稍后重试";
    private static final String AI_INVALID_RESULT_MESSAGE = "AI 服务返回了无效结果";

    private final boolean enabled;
    private final String chatUrl;
    private final String apiKey;
    private final String model;
    private final int maxContextLength;
    private final RestTemplate restTemplate;

    public AiClient(
            @Value("${ai.enabled:false}") boolean enabled,
            @Value("${ai.chat-url:}") String chatUrl,
            @Value("${ai.api-key:}") String apiKey,
            @Value("${ai.model:}") String model,
            @Value("${ai.max-context-length:20000}") int maxContextLength,
            @Value("${deepseek.api-key:}") String deepSeekApiKey,
            @Value("${deepseek.base-url:https://api.deepseek.com}") String deepSeekBaseUrl,
            @Value("${deepseek.model:deepseek-v4-flash}") String deepSeekModel) {
        this.enabled = enabled;
        this.chatUrl = StringUtils.hasText(chatUrl) ? chatUrl : normalizeChatUrl(deepSeekBaseUrl);
        this.apiKey = StringUtils.hasText(apiKey) ? apiKey : deepSeekApiKey;
        this.model = StringUtils.hasText(model) ? model : deepSeekModel;
        this.maxContextLength = maxContextLength;
        log.info("AI client config enabled={} chatUrl={} model={} apiKeyPresent={}",
                this.enabled, this.chatUrl, this.model, StringUtils.hasText(this.apiKey));
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(30000);
        this.restTemplate = new RestTemplate(factory);
    }

    private String normalizeChatUrl(String baseUrl) {
        String url = StringUtils.hasText(baseUrl) ? baseUrl.trim() : "https://api.deepseek.com";
        if (url.endsWith("/chat/completions")) {
            return url;
        }
        return (url.endsWith("/") ? url.substring(0, url.length() - 1) : url) + "/chat/completions";
    }

    public int maxContextLength() {
        return maxContextLength;
    }

    public String chat(String systemPrompt, String userPrompt) {
        validateConfig();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                ),
                "temperature", 0.1
        );
        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(chatUrl, new HttpEntity<>(body, headers), Map.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                log.warn("AI request failed type=non_2xx status={}", response.getStatusCodeValue());
                throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, AI_UNAVAILABLE_MESSAGE);
            }
            String answer = extractAnswer(response.getBody());
            if (!StringUtils.hasText(answer)) {
                log.warn("AI request failed type=empty_answer");
                throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, AI_INVALID_RESULT_MESSAGE);
            }
            return answer.trim();
        } catch (AiServiceException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            log.warn("AI request failed type=non_2xx status={} exception={}", ex.getRawStatusCode(), ex.getClass().getSimpleName());
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, AI_UNAVAILABLE_MESSAGE, ex);
        } catch (ResourceAccessException ex) {
            log.warn("AI request failed type=timeout_or_network exception={}", ex.getClass().getSimpleName());
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, "AI 服务连接超时或暂不可用，请稍后重试", ex);
        } catch (RestClientException ex) {
            log.warn("AI request failed type=client_error exception={}", ex.getClass().getSimpleName());
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, AI_INVALID_RESULT_MESSAGE, ex);
        }
    }

    private void validateConfig() {
        if (!enabled) {
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, "AI_ENABLED is false");
        }
        if (!StringUtils.hasText(chatUrl)) {
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, "AI_CHAT_URL is not configured");
        }
        if (!StringUtils.hasText(apiKey)) {
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, "AI_API_KEY is not configured");
        }
        if (!StringUtils.hasText(model)) {
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, "AI_MODEL is not configured");
        }
    }

    @SuppressWarnings("unchecked")
    private String extractAnswer(Map<String, Object> body) {
        if (body == null) {
            log.warn("AI request failed type=empty_body");
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, AI_INVALID_RESULT_MESSAGE);
        }
        Object choices = body.get("choices");
        if (!(choices instanceof List) || ((List<?>) choices).isEmpty()) {
            log.warn("AI request failed type=missing_choices");
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, AI_INVALID_RESULT_MESSAGE);
        }
        Object first = ((List<?>) choices).get(0);
        if (!(first instanceof Map)) {
            log.warn("AI request failed type=invalid_choice");
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, AI_INVALID_RESULT_MESSAGE);
        }
        Object message = ((Map<String, Object>) first).get("message");
        if (message instanceof Map) {
            Object content = ((Map<String, Object>) message).get("content");
            return content == null ? "" : String.valueOf(content);
        }
        Object text = ((Map<String, Object>) first).get("text");
        return text == null ? "" : String.valueOf(text);
    }

    public static class AiServiceException extends RuntimeException {
        private final HttpStatus status;

        public AiServiceException(HttpStatus status, String message) {
            super(message);
            this.status = status;
        }

        public AiServiceException(HttpStatus status, String message, Throwable cause) {
            super(message, cause);
            this.status = status;
        }

        public HttpStatus getStatus() {
            return status;
        }
    }
}
