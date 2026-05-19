package com.ecommerce.agent.service;

import com.ecommerce.agent.config.BillingProperties;
import com.ecommerce.agent.credit.CreditAction;
import com.ecommerce.agent.credit.CreditChargeResult;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CreditBillingService {

    private final QuotaService quotaService;
    private final CreditService creditService;
    private final BillingProperties billingProperties;

    public CreditChargeResult charge(Long userId, CreditAction action, int configuredCost) {
        int cost = configuredCost > 0 ? configuredCost : billingProperties.costFor(action);
        int remaining = quotaService.getRemaining(userId);
        if (remaining > 0) {
            quotaService.consumeQuota(userId);
            return CreditChargeResult.freeQuota(action);
        }
        creditService.consumeCredits(userId, cost, action.name(),
                action.name() + " 消费 " + cost + " 积分");
        return CreditChargeResult.credits(cost, action);
    }

    public void refund(Long userId, CreditChargeResult charge) {
        if (charge == null) {
            return;
        }
        if (charge.isUsedFreeQuota()) {
            quotaService.refundOne(userId);
            return;
        }
        if (charge.getCreditsCharged() > 0) {
            creditService.addCredits(userId, charge.getCreditsCharged(),
                    CreditService.BIZ_REFUND, charge.getAction().name(),
                    "AI 调用失败退回积分");
        }
    }

    public void ensureSufficient(Long userId, CreditAction action, int configuredCost) {
        int cost = configuredCost > 0 ? configuredCost : billingProperties.costFor(action);
        if (quotaService.getRemaining(userId) > 0) {
            return;
        }
        if (creditService.getBalance(userId) < cost) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "今日免费次数已用完且积分不足（需要 " + cost + " 积分），请前往充值");
        }
    }
}
