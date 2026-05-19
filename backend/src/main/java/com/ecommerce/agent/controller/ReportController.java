package com.ecommerce.agent.controller;

import com.ecommerce.agent.annotation.RateLimit;
import com.ecommerce.agent.annotation.RequirePro;
import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.dto.ReportGenerateRequest;
import com.ecommerce.agent.entity.Report;
import com.ecommerce.agent.mapper.ReportMapper;
import com.ecommerce.agent.service.AsyncReportService;
import com.ecommerce.agent.service.PdfExportService;
import com.ecommerce.agent.service.ReportService;
import com.ecommerce.agent.service.TaskTrackerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final PdfExportService pdfExportService;
    private final ReportMapper reportMapper;
    private final AsyncReportService asyncReportService;
    private final TaskTrackerService taskTrackerService;

    @RateLimit(maxRequests = 3, windowSeconds = 60)
    @PostMapping("/generate")
    public ApiResponse<Map<String, Object>> generate(@RequestBody ReportGenerateRequest request) {
        return ApiResponse.ok(reportService.generate(
                request.getFileId(), request.getDateFrom(), request.getDateTo()));
    }

    @RateLimit(maxRequests = 3, windowSeconds = 60)
    @PostMapping("/async-generate")
    public ApiResponse<Map<String, String>> asyncGenerate(@RequestBody ReportGenerateRequest request) {
        String taskId = taskTrackerService.createTask("report");
        asyncReportService.runAsync(taskId, request.getFileId(),
                request.getDateFrom(), request.getDateTo());
        return ApiResponse.ok(Map.of("taskId", taskId));
    }

    @GetMapping("/task/{taskId}")
    public ApiResponse<Map<String, Object>> taskStatus(@PathVariable String taskId) {
        Map<String, Object> task = taskTrackerService.getTask(taskId);
        if (task == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "任务不存在或已过期");
        }
        return ApiResponse.ok(task);
    }

    /** 必须写在 /{reportId} 之前，避免 by-file 被当成 reportId */
    @GetMapping("/by-file")
    public ApiResponse<Map<String, Object>> getByFileId(@RequestParam Long fileId) {
        return ApiResponse.ok(reportService.getByFileId(fileId));
    }

    @GetMapping("/list")
    public ApiResponse<List<Map<String, Object>>> list() {
        return ApiResponse.ok(reportService.listByUser(UserContext.getUserId()));
    }

    @RequirePro
    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exportPdf(@RequestParam Long reportId) {
        reportService.getById(reportId);
        Report report = reportMapper.selectById(reportId);
        if (report == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "报告不存在");
        }
        byte[] pdf = pdfExportService.exportReportPdf(reportId);
        LocalDate date = report.getDateTo() != null ? report.getDateTo()
                : (report.getCreatedAt() != null ? report.getCreatedAt().toLocalDate() : LocalDate.now());
        String filename = pdfExportService.suggestFilename(date);
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/{reportId}")
    public ApiResponse<Map<String, Object>> getReport(@PathVariable Long reportId) {
        return ApiResponse.ok(reportService.getById(reportId));
    }
}
