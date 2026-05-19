package com.ecommerce.agent.aspect;

import com.ecommerce.agent.annotation.RequirePro;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.service.PlanService;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Aspect
@Component
@Order(10)
@RequiredArgsConstructor
public class ProPlanAspect {

    private final PlanService planService;

    @Around("@annotation(requirePro)")
    public Object around(ProceedingJoinPoint pjp, RequirePro requirePro) throws Throwable {
        Long userId = UserContext.getUserId();
        if (!planService.isPro(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "该功能仅限 Pro 版，请前往账单页购买 Pro 套餐");
        }
        return pjp.proceed();
    }
}
