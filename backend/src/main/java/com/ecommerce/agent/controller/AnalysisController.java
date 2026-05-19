package com.ecommerce.agent.controller;

import com.ecommerce.agent.annotation.RateLimit;
import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.service.AnalysisService;
import com.ecommerce.agent.service.AsyncAnalysisService;
import com.ecommerce.agent.service.TaskTrackerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/analysis")
@RequiredArgsConstructor
public class AnalysisController {

    private final AnalysisService analysisService;
    private final AsyncAnalysisService asyncAnalysisService;
    private final TaskTrackerService taskTrackerService;

    @RateLimit(maxRequests = 3, windowSeconds = 60)
    @PostMapping("/run/{fileId}")
    public ApiResponse<Map<String, Object>> run(@PathVariable Long fileId) {
        return ApiResponse.ok(analysisService.runAnalysis(fileId));
    }

    @RateLimit(maxRequests = 3, windowSeconds = 60)
    @PostMapping("/async-run/{fileId}")
    public ApiResponse<Map<String, String>> asyncRun(@PathVariable Long fileId) {
        String taskId = taskTrackerService.createTask("analysis");
        asyncAnalysisService.runAsync(taskId, fileId);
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

    @GetMapping("/result")
    public ApiResponse<Map<String, Object>> result(@RequestParam Long fileId) {
        return ApiResponse.ok(analysisService.getResult(fileId));
    }
}
