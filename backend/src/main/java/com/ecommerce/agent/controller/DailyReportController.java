package com.ecommerce.agent.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.entity.DailyReport;
import com.ecommerce.agent.mapper.DailyReportMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/daily-reports")
@RequiredArgsConstructor
public class DailyReportController {

    private final DailyReportMapper dailyReportMapper;

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list() {
        Long userId = UserContext.getUserId();
        List<DailyReport> reports = dailyReportMapper.selectList(
                new LambdaQueryWrapper<DailyReport>()
                        .eq(DailyReport::getUserId, userId)
                        .orderByDesc(DailyReport::getReportDate));
        List<Map<String, Object>> result = reports.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("reportDate", r.getReportDate().toString());
            m.put("content", r.getContent());
            m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
            return m;
        }).collect(Collectors.toList());
        return ApiResponse.ok(result);
    }
}
