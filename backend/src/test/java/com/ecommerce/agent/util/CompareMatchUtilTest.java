package com.ecommerce.agent.util;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompareMatchUtilTest {

    @Test
    void normalize_stripsSpacesAndCase() {
        assertEquals("无线蓝牙耳机", CompareMatchUtil.normalize(" 无线蓝牙耳机 "));
    }

    @Test
    void namesMatch_exact() {
        assertTrue(CompareMatchUtil.namesMatch("运动水杯", "运动水杯"));
    }

    @Test
    void namesMatch_contains() {
        assertTrue(CompareMatchUtil.namesMatch("运动水杯", "运动水杯500ml"));
    }

    @Test
    void namesMatch_rejectsUnrelated() {
        assertFalse(CompareMatchUtil.namesMatch("瑜伽垫", "智能手环"));
    }

    @Test
    void matchProducts_returnsPairs() {
        List<Map<String, Object>> own = List.of(
                new java.util.LinkedHashMap<>(Map.of("productName", "运动水杯", "gmv7d", 1000)));
        List<Map<String, Object>> comp = List.of(
                new java.util.LinkedHashMap<>(Map.of("productName", "运动水杯500ml", "price", 39.9)));
        var pairs = CompareMatchUtil.matchProducts(own, comp);
        assertEquals(1, pairs.size());
        assertEquals("M1", pairs.get(0).get("matchId"));
    }
}
