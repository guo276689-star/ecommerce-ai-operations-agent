package com.ecommerce.agent.client;

import com.ecommerce.agent.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * 调用 Python AI 服务（RestTemplate + 显式 JSON 字符串）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiServiceClient {

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate = new RestTemplate();

    public String postJson(String path, Object body) throws Exception {
        AiUsageHolder.clear();
        String json = objectMapper.writeValueAsString(body);
        String base = appProperties.getAiServiceUrl().replaceAll("/$", "");
        String url = base + (path.startsWith("/") ? path : "/" + path);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>(json, headers);

        log.info("调用 AI 服务 POST {} bodyLength={}", url, json.length());

        ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);
        String responseBody = response.getBody();
        if (!response.getStatusCode().is2xxSuccessful() || responseBody == null) {
            throw new RuntimeException("HTTP " + response.getStatusCode().value() + ": " + responseBody);
        }
        extractUsage(responseBody);
        return responseBody;
    }

    private void extractUsage(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode usage = root.path("usage");
            if (!usage.isMissingNode()) {
                int prompt = usage.path("prompt_tokens").asInt(0);
                int completion = usage.path("completion_tokens").asInt(0);
                AiUsageHolder.set(new AiUsageHolder.AiUsage(prompt, completion));
            }
        } catch (Exception ignored) {
            AiUsageHolder.clear();
        }
    }
}
