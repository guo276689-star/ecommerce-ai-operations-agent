package com.ecommerce.agent.plan;

public enum PlanType {
    FREE("free", 1),
    PRO("pro", 3);

    private final String code;
    private final int defaultDailyLimit;

    PlanType(String code, int defaultDailyLimit) {
        this.code = code;
        this.defaultDailyLimit = defaultDailyLimit;
    }

    public String getCode() {
        return code;
    }

    public int getDefaultDailyLimit() {
        return defaultDailyLimit;
    }

    public static PlanType fromCode(String code) {
        if (code == null) {
            return FREE;
        }
        for (PlanType type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return FREE;
    }

    public boolean isPro() {
        return this == PRO;
    }
}
