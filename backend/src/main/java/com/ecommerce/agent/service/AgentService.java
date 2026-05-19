package com.ecommerce.agent.service;

import com.ecommerce.agent.client.AiServiceClient;
import com.ecommerce.agent.credit.CreditAction;
import com.ecommerce.agent.credit.CreditCheck;
import com.ecommerce.agent.dto.AiAgentQueryRequest;
import com.ecommerce.agent.entity.UploadedFile;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AgentService {

    private final FileService fileService;
    private final AiServiceClient aiServiceClient;
    private final ObjectMapper objectMapper;

    @CreditCheck(action = CreditAction.AGENT_QUERY)
    public Map<String, Object> query(Long fileId, String question) {
        UploadedFile file = fileService.getById(fileId);
        try {
            String filePath = file.getFilePath().replace('\\', '/');
            String body = aiServiceClient.postJson(
                    "/agent/query",
                    new AiAgentQueryRequest(fileId, filePath, question));
            return objectMapper.readValue(body, Map.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Agent 服务调用失败: " + e.getMessage());
        }
    }

    @CreditCheck(action = CreditAction.AGENT_SQL)
    public Map<String, Object> sqlQuery(String question, Long fileId) {
        if (fileId != null) {
            UploadedFile file = fileService.getById(fileId);
            try {
                var payload = new java.util.LinkedHashMap<String, Object>();
                payload.put("question", question);
                payload.put("fileId", fileId);
                payload.put("ownerUserId", file.getUserId());
                String body = aiServiceClient.postJson("/agent/sql", payload);
                return objectMapper.readValue(body, Map.class);
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "SQL Agent 调用失败: " + e.getMessage());
            }
        }
        try {
            String body = aiServiceClient.postJson("/agent/sql", Map.of("question", question));
            return objectMapper.readValue(body, Map.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "SQL Agent 调用失败: " + e.getMessage());
        }
    }
}
