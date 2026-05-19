package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.client.AiServiceClient;
import com.ecommerce.agent.credit.CreditAction;
import com.ecommerce.agent.credit.CreditCheck;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.dto.AiReportRequest;
import com.ecommerce.agent.entity.Report;
import com.ecommerce.agent.entity.UploadedFile;
import com.ecommerce.agent.mapper.ReportMapper;
import com.ecommerce.agent.shop.DataKind;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportMapper reportMapper;
    private final FileService fileService;
    private final AiServiceClient aiServiceClient;
    private final ObjectMapper objectMapper;

    @CreditCheck(action = CreditAction.REPORT)
    @Transactional
    public Map<String, Object> generate(Long fileId, String dateFrom, String dateTo) {
        UploadedFile file = fileService.getById(fileId);
        if (DataKind.COMPETITOR_SNAPSHOT.equals(file.getDataKind())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "竞品快照数据不支持生成运营日报，请使用竞品对比功能");
        }
        Long userId = UserContext.getUserId();

        String filePath = file.getFilePath().replace('\\', '/');
        String dateFromVal = dateFrom != null ? dateFrom : "";
        String dateToVal = dateTo != null ? dateTo : "";

        try {
            String responseBody = aiServiceClient.postJson(
                    "/report/generate",
                    new AiReportRequest(fileId, filePath, dateFromVal, dateToVal));

            JsonNode root = objectMapper.readTree(responseBody);
            String content = root.path("content").asText();

            Report report = new Report();
            report.setFileId(fileId);
            report.setUserId(userId);
            report.setContent(content);
            if (dateFrom != null && !dateFrom.isBlank()) {
                report.setDateFrom(LocalDate.parse(dateFrom));
            }
            if (dateTo != null && !dateTo.isBlank()) {
                report.setDateTo(LocalDate.parse(dateTo));
            }
            report.setCreatedAt(LocalDateTime.now());
            reportMapper.insert(report);

            Map<String, Object> result = new HashMap<>();
            result.put("reportId", report.getId());
            result.put("fileId", fileId);
            result.put("content", content);
            result.put("createdAt", report.getCreatedAt().toString());
            return result;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "报告生成失败: " + e.getMessage());
        }
    }

    public Map<String, Object> getById(Long reportId) {
        Report report = reportMapper.selectById(reportId);
        if (report == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "报告不存在");
        }
        Long userId = UserContext.getUserId();
        if (!report.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问该报告");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("reportId", report.getId());
        result.put("fileId", report.getFileId());
        result.put("content", report.getContent());
        result.put("dateFrom", report.getDateFrom() != null ? report.getDateFrom().toString() : null);
        result.put("dateTo", report.getDateTo() != null ? report.getDateTo().toString() : null);
        result.put("createdAt", report.getCreatedAt().toString());
        return result;
    }

    public Map<String, Object> getByFileId(Long fileId) {
        Report report = reportMapper.selectOne(
                new LambdaQueryWrapper<Report>().eq(Report::getFileId, fileId)
                        .orderByDesc(Report::getCreatedAt).last("LIMIT 1"));
        if (report == null) {
            return null;
        }
        Long userId = UserContext.getUserId();
        if (!report.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问该报告");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("reportId", report.getId());
        result.put("fileId", report.getFileId());
        result.put("content", report.getContent());
        result.put("dateFrom", report.getDateFrom() != null ? report.getDateFrom().toString() : null);
        result.put("dateTo", report.getDateTo() != null ? report.getDateTo().toString() : null);
        result.put("createdAt", report.getCreatedAt().toString());
        return result;
    }

    public List<Map<String, Object>> listByUser(Long userId) {
        List<Report> reports = reportMapper.selectList(
                new LambdaQueryWrapper<Report>()
                        .eq(Report::getUserId, userId)
                        .orderByDesc(Report::getCreatedAt));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Report r : reports) {
            Map<String, Object> m = new HashMap<>();
            m.put("reportId", r.getId());
            m.put("fileId", r.getFileId());
            m.put("content", r.getContent());
            m.put("dateFrom", r.getDateFrom() != null ? r.getDateFrom().toString() : null);
            m.put("dateTo", r.getDateTo() != null ? r.getDateTo().toString() : null);
            m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
            result.add(m);
        }
        return result;
    }
}
