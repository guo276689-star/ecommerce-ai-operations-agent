package com.ecommerce.agent.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AsyncReportService {

    private final ReportService reportService;
    private final TaskTrackerService taskTrackerService;

    @Async("aiTaskExecutor")
    public void runAsync(String taskId, Long fileId, String dateFrom, String dateTo) {
        try {
            taskTrackerService.updateRunning(taskId);
            Map<String, Object> result = reportService.generate(fileId, dateFrom, dateTo);
            taskTrackerService.updateCompleted(taskId, result);
        } catch (Exception e) {
            log.error("Async report task {} failed: {}", taskId, e.getMessage());
            taskTrackerService.updateFailed(taskId, e.getMessage());
        }
    }
}
