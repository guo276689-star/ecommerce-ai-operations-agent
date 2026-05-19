package com.ecommerce.agent.scheduler;

import com.ecommerce.agent.entity.UserPlan;
import com.ecommerce.agent.service.PlanService;
import com.ecommerce.agent.service.UserProfileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionExpireScheduler {

    private final PlanService planService;
    private final UserProfileService userProfileService;

    @Scheduled(cron = "0 5 0 * * ?")
    public void downgradeExpiredPro() {
        List<UserPlan> expired = planService.findExpiredProPlans();
        for (UserPlan plan : expired) {
            planService.downgradeToFree(plan.getUserId());
            userProfileService.evictUserCache(plan.getUserId());
            log.info("Pro 已过期，降级为免费版 userId={}", plan.getUserId());
        }
    }
}
