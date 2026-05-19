package com.ecommerce.agent.admin;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.service.AdminStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminStatsService adminStatsService;

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview(
            @RequestParam(defaultValue = "7d") String range) {
        return ApiResponse.ok(adminStatsService.getOverview(range));
    }

    @GetMapping("/trends")
    public ApiResponse<List<Map<String, Object>>> trends(
            @RequestParam(defaultValue = "registrations") String metric,
            @RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(adminStatsService.getTrend(metric, Math.min(days, 90)));
    }
}
