package com.ecommerce.agent.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminLedgerServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private AdminLedgerService adminLedgerService;

    @Test
    void search_withBizType_buildsQuery() {
        when(jdbcTemplate.queryForObject(contains("COUNT"), eq(Long.class), any(Object[].class)))
                .thenReturn(2L);
        when(jdbcTemplate.query(contains("credit_ledger"), any(RowMapper.class), any(Object[].class)))
                .thenReturn(java.util.List.of());

        var result = adminLedgerService.search(1, 20, null, "RECHARGE", null, null, null);

        assertEquals(2L, result.get("total"));
    }
}
