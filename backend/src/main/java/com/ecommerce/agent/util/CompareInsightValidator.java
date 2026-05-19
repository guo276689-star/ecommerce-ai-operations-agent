package com.ecommerce.agent.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CompareInsightValidator {

    private CompareInsightValidator() {
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> filter(Map<String, Object> parsed, Set<String> allowedNames) {
        Object raw = parsed.get("insights");
        List<Map<String, Object>> kept = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (!(item instanceof Map<?, ?> map)) {
                    continue;
                }
                Map<String, Object> m = (Map<String, Object>) map;
                String pname = String.valueOf(m.getOrDefault("productName", "")).trim();
                if (!allowedNames.contains(pname)) {
                    continue;
                }
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("productName", pname);
                String type = String.valueOf(m.getOrDefault("type", "neutral"));
                row.put("type", type.length() > 32 ? type.substring(0, 32) : type);
                String summary = String.valueOf(m.getOrDefault("summary", ""));
                row.put("summary", summary.length() > 500 ? summary.substring(0, 500) : summary);
                Object ev = m.get("evidenceIds");
                row.put("evidenceIds", ev instanceof List<?> ? ev : List.of());
                kept.add(row);
                if (kept.size() >= 5) {
                    break;
                }
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("insights", kept);
        out.put("disclaimer", String.valueOf(parsed.getOrDefault("disclaimer", "")).substring(0, Math.min(300, String.valueOf(parsed.get("disclaimer")).length())));
        return out;
    }
}
