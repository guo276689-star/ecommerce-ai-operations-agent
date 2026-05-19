package com.ecommerce.agent.shop;

public final class DataKind {

    public static final String OWN_ORDERS = "OWN_ORDERS";
    public static final String COMPETITOR_SNAPSHOT = "COMPETITOR_SNAPSHOT";

    private DataKind() {
    }

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return OWN_ORDERS;
        }
        String v = raw.trim().toUpperCase();
        if (COMPETITOR_SNAPSHOT.equals(v)) {
            return COMPETITOR_SNAPSHOT;
        }
        return OWN_ORDERS;
    }
}
