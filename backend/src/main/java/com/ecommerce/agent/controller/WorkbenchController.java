package com.ecommerce.agent.controller;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.service.WorkbenchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/workbench")
@RequiredArgsConstructor
public class WorkbenchController {

    private final WorkbenchService workbenchService;

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview(
            @RequestParam(defaultValue = "7") int days,
            @RequestParam(required = false) Long shopId) {
        return ApiResponse.ok(workbenchService.overview(days, shopId));
    }

    @GetMapping("/trends")
    public ApiResponse<List<Map<String, Object>>> trends(
            @RequestParam(defaultValue = "7") int days,
            @RequestParam(defaultValue = "gmv") String metric,
            @RequestParam(required = false) Long shopId) {
        return ApiResponse.ok(workbenchService.trends(days, metric, shopId));
    }

    @GetMapping("/signals")
    public ApiResponse<Map<String, Object>> signals(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(workbenchService.listSignals(page, size));
    }

    @PostMapping("/signals/{id}/read")
    public ApiResponse<Void> markSignalRead(@PathVariable Long id) {
        workbenchService.markSignalRead(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/notifications")
    public ApiResponse<Map<String, Object>> notifications(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(workbenchService.listNotifications(page, size));
    }
}
