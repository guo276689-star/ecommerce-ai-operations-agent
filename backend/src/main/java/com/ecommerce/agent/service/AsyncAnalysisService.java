package com.ecommerce.agent.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AsyncAnalysisService {

    private final AnalysisService analysisService;
    private final TaskTrackerService taskTrackerService;

    @Async("aiTaskExecutor")
    public void runAsync(String taskId, Long fileId) {
        try {
            taskTrackerService.updateRunning(taskId);
            Map<String, Object> result = analysisService.runAnalysis(fileId);
            taskTrackerService.updateCompleted(taskId, result);
        } catch (Exception e) {
            log.error("Async analysis task {} failed: {}", taskId, e.getMessage());
            taskTrackerService.updateFailed(taskId, e.getMessage());
        }
    }
}
