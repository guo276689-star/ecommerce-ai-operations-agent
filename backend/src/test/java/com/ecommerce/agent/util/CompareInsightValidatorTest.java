package com.ecommerce.agent.util;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompareInsightValidatorTest {

    @Test
    void filter_dropsUnknownProductNames() {
        Set<String> allowed = Set.of("运动水杯", "运动水杯Pro");
        Map<String, Object> parsed = Map.of(
                "insights", List.of(
                        Map.of("productName", "运动水杯", "type", "price_risk", "summary", "ok", "evidenceIds", List.of("M1")),
                        Map.of("productName", "虚构商品", "type", "neutral", "summary", "bad", "evidenceIds", List.of())
                ),
                "disclaimer", "test"
        );
        Map<String, Object> out = CompareInsightValidator.filter(parsed, allowed);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> insights = (List<Map<String, Object>>) out.get("insights");
        assertEquals(1, insights.size());
        assertEquals("运动水杯", insights.get(0).get("productName"));
    }
}
