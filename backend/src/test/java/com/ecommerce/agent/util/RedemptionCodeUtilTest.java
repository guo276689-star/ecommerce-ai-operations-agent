package com.ecommerce.agent.util;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RedemptionCodeUtilTest {

    @Test
    void generateCode_hasExpectedLengthAndCharset() {
        String code = RedemptionCodeUtil.generateCode();
        String normalized = RedemptionCodeUtil.normalizeInput(code);
        assertEquals(16, normalized.length());
        assertTrue(normalized.matches("[A-Z2-9]{16}"));
    }

    @Test
    void normalizeInput_stripsDashesAndUppercases() {
        assertEquals("ABCD1234EFGH5678", RedemptionCodeUtil.normalizeInput("abcd-1234-efgh-5678"));
    }

    @Test
    void generateBatch_producesUniqueCodes() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            codes.add(RedemptionCodeUtil.generateCode());
        }
        assertEquals(100, codes.size());
    }

    @Test
    void formatDisplay_addsDashes() {
        assertEquals("ABCD-2345-EFGH-6789", RedemptionCodeUtil.formatDisplay("ABCD2345EFGH6789"));
    }

    @Test
    void isValidFormat_rejectsAmbiguousPatterns() {
        assertFalse(RedemptionCodeUtil.isValidFormat("short"));
        assertFalse(RedemptionCodeUtil.isValidFormat("ABCD1234EFGH5678"));
        assertTrue(RedemptionCodeUtil.isValidFormat("ABCD2345EFGH6789"));
    }
}
