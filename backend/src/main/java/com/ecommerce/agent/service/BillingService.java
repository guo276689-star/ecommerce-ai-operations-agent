package com.ecommerce.agent.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BillingService {

    private final CreditService creditService;
    private final PlanService planService;
    private final QuotaService quotaService;

    public Map<String, Object> getWallet(Long userId) {
        creditService.initWallet(userId);
        Map<String, Object> plan = planService.getPlanInfo(userId);
        int balance = creditService.getBalance(userId);
        int freeTotal = planService.getDailyFreeQuota(userId);
        int freeRemaining = quotaService.getRemaining(userId);

        Map<String, Object> wallet = new LinkedHashMap<>();
        wallet.put("balance", balance);
        wallet.put("freeRemaining", freeRemaining);
        wallet.put("freeTotal", freeTotal);
        wallet.put("pro", plan.get("pro"));
        wallet.put("planLabel", plan.get("planLabel"));
        wallet.put("expireAt", plan.get("expireAt"));
        return wallet;
    }
}
