package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.credit.CreditAction;
import com.ecommerce.agent.credit.CreditCheck;
import com.ecommerce.agent.client.AiServiceClient;
import com.ecommerce.agent.dto.AiAnalyzeRequest;
import com.ecommerce.agent.entity.AnalysisResult;
import com.ecommerce.agent.entity.UploadedFile;
import com.ecommerce.agent.mapper.AnalysisResultMapper;
import com.ecommerce.agent.shop.DataKind;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AnalysisService {

    private final FileService fileService;
    private final AnalysisResultMapper analysisResultMapper;
    private final AiServiceClient aiServiceClient;
    private final AnalysisCacheService analysisCacheService;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<AnalysisService> self;

    @CreditCheck(action = CreditAction.ANALYZE)
    @Transactional
    public Map<String, Object> runAnalysis(Long fileId) {
        analysisCacheService.evict(fileId);
        UploadedFile file = fileService.getById(fileId);
        if (DataKind.COMPETITOR_SNAPSHOT.equals(file.getDataKind())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "竞品快照数据不支持标准分析，请使用竞品对比功能");
        }
        try {
            String filePath = file.getFilePath().replace('\\', '/');
            String responseBody = aiServiceClient.postJson(
                    "/analyze", new AiAnalyzeRequest(fileId, filePath));

            JsonNode root = objectMapper.readTree(responseBody);
            saveResult(fileId, root);
            Map<String, Object> result = toResultMap(root);
            analysisCacheService.put(fileId, result);
            return result;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "AI 分析服务调用失败: " + e.getMessage());
        }
    }

    public Map<String, Object> getResult(Long fileId) {
        Optional<Map<String, Object>> cached = analysisCacheService.get(fileId);
        if (cached.isPresent()) {
            return cached.get();
        }

        UploadedFile file = fileService.getById(fileId);
        if (DataKind.COMPETITOR_SNAPSHOT.equals(file.getDataKind())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "竞品快照数据不支持标准分析，请使用竞品对比功能");
        }
        AnalysisResult stored = analysisResultMapper.selectOne(
                new LambdaQueryWrapper<AnalysisResult>().eq(AnalysisResult::getFileId, fileId));
        if (stored == null) {
            return self.getObject().runAnalysis(fileId);
        }
        try {
            Map<String, Object> map = new HashMap<>();
            map.put("fileId", fileId);
            map.put("summary", stored.getSummary());
            map.put("metrics", objectMapper.readTree(stored.getMetricsJson()));
            map.put("suggestions", objectMapper.readTree(stored.getSuggestionsJson()));
            map.put("chartData", objectMapper.readTree(stored.getChartDataJson()));
            analysisCacheService.put(fileId, map);
            return map;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "解析分析结果失败");
        }
    }

    private void saveResult(Long fileId, JsonNode root) throws Exception {
        AnalysisResult existing = analysisResultMapper.selectOne(
                new LambdaQueryWrapper<AnalysisResult>().eq(AnalysisResult::getFileId, fileId));
        AnalysisResult record = existing != null ? existing : new AnalysisResult();
        record.setFileId(fileId);
        record.setSummary(root.path("summary").asText());
        record.setMetricsJson(objectMapper.writeValueAsString(root.path("metrics")));
        record.setSuggestionsJson(objectMapper.writeValueAsString(root.path("suggestions")));
        record.setChartDataJson(objectMapper.writeValueAsString(root.path("chartData")));
        record.setCreatedAt(LocalDateTime.now());
        if (existing != null) {
            analysisResultMapper.updateById(record);
        } else {
            analysisResultMapper.insert(record);
        }
    }

    private Map<String, Object> toResultMap(JsonNode root) throws Exception {
        Map<String, Object> map = new HashMap<>();
        map.put("fileId", root.path("fileId").asLong());
        map.put("summary", root.path("summary").asText());
        map.put("metrics", objectMapper.readValue(root.path("metrics").toString(), Object.class));
        map.put("suggestions", objectMapper.readValue(root.path("suggestions").toString(), Object.class));
        map.put("chartData", objectMapper.readValue(root.path("chartData").toString(), Object.class));
        return map;
    }
}
