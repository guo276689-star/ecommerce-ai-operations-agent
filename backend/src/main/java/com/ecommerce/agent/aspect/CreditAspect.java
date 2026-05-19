package com.ecommerce.agent.aspect;

import com.ecommerce.agent.client.AiUsageHolder;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.credit.CreditChargeResult;
import com.ecommerce.agent.credit.CreditCheck;
import com.ecommerce.agent.service.AiUsageLogService;
import com.ecommerce.agent.service.CreditBillingService;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Order(20)
@RequiredArgsConstructor
public class CreditAspect {

    private final CreditBillingService creditBillingService;
    private final AiUsageLogService aiUsageLogService;

    @Around("@annotation(creditCheck)")
    public Object around(ProceedingJoinPoint pjp, CreditCheck creditCheck) throws Throwable {
        Long userId = UserContext.getUserId();
        CreditChargeResult charge = creditBillingService.charge(
                userId, creditCheck.action(), creditCheck.cost());
        try {
            Object result = pjp.proceed();
            AiUsageHolder.AiUsage usage = AiUsageHolder.getAndClear();
            aiUsageLogService.log(userId, creditCheck.action(), charge,
                    extractFileId(pjp), usage);
            return result;
        } catch (Throwable t) {
            AiUsageHolder.clear();
            creditBillingService.refund(userId, charge);
            throw t;
        }
    }

    private Long extractFileId(ProceedingJoinPoint pjp) {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        String[] names = sig.getParameterNames();
        Object[] args = pjp.getArgs();
        if (names == null) {
            return null;
        }
        for (int i = 0; i < names.length; i++) {
            if ("fileId".equals(names[i]) && args[i] instanceof Long id) {
                return id;
            }
            if ("reportId".equals(names[i]) && args[i] instanceof Long id) {
                return id;
            }
        }
        return null;
    }
}
