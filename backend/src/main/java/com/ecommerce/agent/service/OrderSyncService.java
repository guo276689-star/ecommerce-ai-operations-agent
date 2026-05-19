package com.ecommerce.agent.service;

import com.ecommerce.agent.client.AiServiceClient;
import com.ecommerce.agent.dto.AiOrdersImportRequest;
import com.ecommerce.agent.entity.UploadedFile;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderSyncService {

    private final AiServiceClient aiServiceClient;
    private final ObjectMapper objectMapper;

    public void syncUploadedFile(UploadedFile file) {
        try {
            String filePath = file.getFilePath().replace('\\', '/');
            String body = aiServiceClient.postJson(
                    "/orders/import",
                    new AiOrdersImportRequest(file.getId(), filePath, file.getUserId()));
            JsonNode root = objectMapper.readTree(body);
            log.info("订单入库完成 fileId={} imported={} range={} ~ {}",
                    file.getId(),
                    root.path("imported").asInt(),
                    root.path("dateFrom").asText(null),
                    root.path("dateTo").asText(null));
        } catch (Exception e) {
            log.warn("订单入库失败 fileId={}: {}", file.getId(), e.getMessage());
        }
    }
}
