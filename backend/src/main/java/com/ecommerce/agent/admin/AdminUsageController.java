package com.ecommerce.agent.admin;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.service.AdminStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/usage")
@RequiredArgsConstructor
public class AdminUsageController {

    private final AdminStatsService adminStatsService;

    @GetMapping("/summary")
    public ApiResponse<Map<String, Object>> summary(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        LocalDateTime start = from != null
                ? LocalDate.parse(from).atStartOfDay()
                : LocalDate.now().minusDays(29).atStartOfDay();
        LocalDateTime end = to != null
                ? LocalDate.parse(to).plusDays(1).atStartOfDay()
                : LocalDate.now().plusDays(1).atStartOfDay();
        return ApiResponse.ok(adminStatsService.getUsageSummary(start, end));
    }

    @GetMapping("/logs")
    public ApiResponse<Map<String, Object>> logs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String action) {
        return ApiResponse.ok(adminStatsService.listUsageLogs(page, size, userId, action));
    }
}
