package com.ecommerce.agent.credit;

import lombok.Getter;

@Getter
public class CreditChargeResult {

    private final boolean usedFreeQuota;
    private final int creditsCharged;
    private final CreditAction action;

    private CreditChargeResult(boolean usedFreeQuota, int creditsCharged, CreditAction action) {
        this.usedFreeQuota = usedFreeQuota;
        this.creditsCharged = creditsCharged;
        this.action = action;
    }

    public static CreditChargeResult freeQuota(CreditAction action) {
        return new CreditChargeResult(true, 0, action);
    }

    public static CreditChargeResult credits(int amount, CreditAction action) {
        return new CreditChargeResult(false, amount, action);
    }
}
