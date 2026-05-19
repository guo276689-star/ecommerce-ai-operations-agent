package com.ecommerce.agent.controller;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.service.PlanService;
import com.ecommerce.agent.service.UserProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class PlanController {

    private final PlanService planService;
    private final UserProfileService userProfileService;

    @GetMapping("/plan")
    public ApiResponse<Map<String, Object>> plan() {
        return ApiResponse.ok(planService.getPlanInfo(UserContext.getUserId()));
    }

    @ConditionalOnProperty(name = "app.demo-upgrade-enabled", havingValue = "true")
    @PostMapping("/upgrade")
    public ApiResponse<Map<String, Object>> upgrade() {
        Long userId = UserContext.getUserId();
        Map<String, Object> plan = planService.upgradeToPro(userId);
        userProfileService.evictUserCache(userId);
        return ApiResponse.ok(plan);
    }
}
