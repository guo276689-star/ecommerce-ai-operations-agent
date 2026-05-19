package com.ecommerce.agent.service;

import com.ecommerce.agent.client.AiServiceClient;
import com.ecommerce.agent.dto.AiCompetitorImportRequest;
import com.ecommerce.agent.dto.AiCompetitorValidateRequest;
import com.ecommerce.agent.entity.UploadedFile;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompetitorSyncService {

    private final AiServiceClient aiServiceClient;
    private final ObjectMapper objectMapper;

    public java.util.Map<String, Object> syncCompetitorFile(UploadedFile file) {
        try {
            String filePath = file.getFilePath().replace('\\', '/');
            String body = aiServiceClient.postJson(
                    "/competitor/import",
                    new AiCompetitorImportRequest(file.getId(), filePath, file.getUserId(), file.getShopId()));
            JsonNode root = objectMapper.readTree(body);
            int imported = root.path("imported").asInt();
            log.info("竞品快照入库 fileId={} imported={}", file.getId(), imported);
            java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
            result.put("imported", imported);
            result.put("normalized", root.path("normalized").asBoolean(true));
            java.util.List<String> warnings = new java.util.ArrayList<>();
            JsonNode warnNode = root.path("warnings");
            if (warnNode.isArray()) {
                for (JsonNode w : warnNode) {
                    warnings.add(w.asText());
                }
            }
            result.put("warnings", warnings);
            return result;
        } catch (org.springframework.web.server.ResponseStatusException ex) {
            throw ex;
        } catch (Exception e) {
            log.warn("竞品入库失败 fileId={}: {}", file.getId(), e.getMessage());
            String msg = e.getMessage() != null ? e.getMessage() : "未知错误";
            if (msg.contains("400") || msg.contains("整理后仍无")) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST,
                        "竞品 CSV 无法整理入库，请确认至少包含商品名称列");
            }
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_GATEWAY, "竞品入库失败: " + msg);
        }
    }
}
