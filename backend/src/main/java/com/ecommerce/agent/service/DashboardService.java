package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.entity.AnalysisResult;
import com.ecommerce.agent.entity.Report;
import com.ecommerce.agent.entity.UploadedFile;
import com.ecommerce.agent.shop.DataKind;
import com.ecommerce.agent.mapper.AnalysisResultMapper;
import com.ecommerce.agent.mapper.ReportMapper;
import com.ecommerce.agent.mapper.UploadedFileMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final UploadedFileMapper uploadedFileMapper;
    private final AnalysisResultMapper analysisResultMapper;
    private final ReportMapper reportMapper;
    private final PlanService planService;
    private final ObjectMapper objectMapper;

    public Map<String, Object> getOverview(Long userId) {
        Map<String, Object> overview = new LinkedHashMap<>();
        overview.putAll(planService.getPlanInfo(userId));

        UploadedFile latestFile = uploadedFileMapper.selectOne(
                new LambdaQueryWrapper<UploadedFile>()
                        .eq(UploadedFile::getUserId, userId)
                        .eq(UploadedFile::getDataKind, DataKind.OWN_ORDERS)
                        .orderByDesc(UploadedFile::getUploadedAt)
                        .last("LIMIT 1"));

        if (latestFile == null) {
            overview.put("hasData", false);
            overview.put("alerts", List.of());
            return overview;
        }

        overview.put("hasData", true);
        overview.put("latestFileId", latestFile.getId());
        overview.put("latestFileName", latestFile.getOriginalName());

        AnalysisResult analysis = analysisResultMapper.selectOne(
                new LambdaQueryWrapper<AnalysisResult>()
                        .eq(AnalysisResult::getFileId, latestFile.getId()));

        if (analysis != null) {
            overview.put("lastSummary", analysis.getSummary());
            parseMetrics(overview, analysis.getMetricsJson());
            parseSuggestionsAsAlerts(overview, analysis.getSuggestionsJson());
        } else {
            overview.put("lastSummary", null);
            overview.put("totalSales", 0);
            overview.put("gmv", 0);
            overview.put("newUsers", 0);
            overview.put("conversionRate", null);
            overview.put("alerts", List.of());
        }

        Report latestReport = reportMapper.selectOne(
                new LambdaQueryWrapper<Report>()
                        .eq(Report::getUserId, userId)
                        .orderByDesc(Report::getCreatedAt)
                        .last("LIMIT 1"));
        if (latestReport != null) {
            overview.put("latestReportId", latestReport.getId());
        }

        return overview;
    }

    private void parseMetrics(Map<String, Object> overview, String metricsJson) {
        overview.put("totalSales", 0);
        overview.put("gmv", 0);
        overview.put("newUsers", 0);
        overview.put("conversionRate", null);
        if (metricsJson == null || metricsJson.isBlank()) {
            return;
        }
        try {
            JsonNode metrics = objectMapper.readTree(metricsJson);
            if (metrics.has("totalSales")) {
                overview.put("totalSales", metrics.get("totalSales").asInt());
            } else if (metrics.has("total_sales")) {
                overview.put("totalSales", metrics.get("total_sales").asInt());
            }
            if (metrics.has("totalGmv")) {
                overview.put("gmv", metrics.get("totalGmv").asDouble());
            } else if (metrics.has("total_gmv")) {
                overview.put("gmv", metrics.get("total_gmv").asDouble());
            }
            if (metrics.has("newUsers")) {
                overview.put("newUsers", metrics.get("newUsers").asInt());
            } else if (metrics.has("new_users")) {
                overview.put("newUsers", metrics.get("new_users").asInt());
            }
            if (metrics.has("conversionRate")) {
                overview.put("conversionRate", metrics.get("conversionRate").asDouble());
            } else if (metrics.has("conversion_rate")) {
                overview.put("conversionRate", metrics.get("conversion_rate").asDouble());
            }
        } catch (Exception ignored) {
            // 指标解析失败时保留默认值
        }
    }

    private void parseSuggestionsAsAlerts(Map<String, Object> overview, String suggestionsJson) {
        List<Map<String, String>> alerts = new ArrayList<>();
        if (suggestionsJson == null || suggestionsJson.isBlank()) {
            overview.put("alerts", alerts);
            return;
        }
        try {
            JsonNode suggestions = objectMapper.readTree(suggestionsJson);
            if (suggestions.isArray()) {
                int i = 0;
                for (JsonNode node : suggestions) {
                    String text = node.asText();
                    if (text != null && !text.isBlank()) {
                        Map<String, String> alert = new LinkedHashMap<>();
                        alert.put("level", i == 0 ? "high" : "warning");
                        alert.put("message", text);
                        alerts.add(alert);
                        i++;
                    }
                }
            }
        } catch (Exception ignored) {
            // 建议解析失败
        }
        overview.put("alerts", alerts);
    }
}
