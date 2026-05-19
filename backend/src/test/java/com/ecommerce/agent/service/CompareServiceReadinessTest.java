package com.ecommerce.agent.service;

import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.entity.ShopProfile;
import com.ecommerce.agent.shop.ShopProfileType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompareServiceReadinessTest {

    @Mock
    private ShopProfileService shopProfileService;
    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private com.ecommerce.agent.client.AiServiceClient aiServiceClient;
    @Mock
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    @Mock
    private WorkbenchNotificationService workbenchNotificationService;

    @InjectMocks
    private CompareService compareService;

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void compareReadiness_readyWhenAnalyzed() {
        UserContext.setUserId(1L);
        ShopProfile own = new ShopProfile();
        own.setId(10L);
        own.setProfileType(ShopProfileType.OWN);
        when(shopProfileService.requireOwned(10L)).thenReturn(own);
        when(jdbcTemplate.queryForList(any(String.class), eq(1L), eq(10L), eq("OWN_ORDERS")))
                .thenReturn(List.of(Map.of("fileId", 5L, "fileName", "orders.csv")));

        Map<String, Object> out = compareService.compareReadiness(10L);
        assertTrue((Boolean) out.get("ready"));
        assertEquals(5L, ((Number) out.get("analyzedFileId")).longValue());
    }

    @Test
    void compareReadiness_notReadyWithoutAnalysis() {
        UserContext.setUserId(1L);
        ShopProfile own = new ShopProfile();
        own.setId(10L);
        own.setProfileType(ShopProfileType.OWN);
        when(shopProfileService.requireOwned(10L)).thenReturn(own);
        when(jdbcTemplate.queryForList(any(String.class), eq(1L), eq(10L), eq("OWN_ORDERS")))
                .thenReturn(List.of())
                .thenReturn(List.of());

        Map<String, Object> out = compareService.compareReadiness(10L);
        assertFalse((Boolean) out.get("ready"));
    }

    @Test
    void compareReadiness_pendingFileWhenUploadedNotAnalyzed() {
        UserContext.setUserId(1L);
        ShopProfile own = new ShopProfile();
        own.setId(10L);
        own.setProfileType(ShopProfileType.OWN);
        when(shopProfileService.requireOwned(10L)).thenReturn(own);
        when(jdbcTemplate.queryForList(any(String.class), eq(1L), eq(10L), eq("OWN_ORDERS")))
                .thenReturn(List.of())
                .thenReturn(List.of(Map.of("fileId", 8L, "fileName", "pending.csv")));

        Map<String, Object> out = compareService.compareReadiness(10L);
        assertFalse((Boolean) out.get("ready"));
        assertEquals(8L, ((Number) out.get("pendingFileId")).longValue());
    }
}
