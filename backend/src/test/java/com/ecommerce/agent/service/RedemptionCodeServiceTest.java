package com.ecommerce.agent.service;

import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.entity.CreditRedemptionCode;
import com.ecommerce.agent.mapper.CreditRedemptionCodeMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedemptionCodeServiceTest {

    @Mock
    private CreditRedemptionCodeMapper redemptionCodeMapper;
    @Mock
    private CreditService creditService;
    @Mock
    private AdminAuditService adminAuditService;

    @InjectMocks
    private RedemptionCodeService redemptionCodeService;

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void redeem_validCode_addsCredits() {
        UserContext.setUserId(99L);
        CreditRedemptionCode row = new CreditRedemptionCode();
        row.setId(1L);
        row.setCode("ABCD2345EFGH6789");
        row.setCredits(100);
        row.setStatus(CreditRedemptionCode.STATUS_UNUSED);
        when(redemptionCodeMapper.selectByCodeForUpdate("ABCD2345EFGH6789")).thenReturn(row);
        when(redemptionCodeMapper.markUsed(1L, 99L)).thenReturn(1);

        int added = redemptionCodeService.redeem(99L, "ABCD-2345-EFGH-6789");

        assertEquals(100, added);
        verify(creditService).addCredits(eq(99L), eq(100), eq(CreditService.BIZ_REDEEM),
                eq("ABCD2345EFGH6789"), any());
    }
}
