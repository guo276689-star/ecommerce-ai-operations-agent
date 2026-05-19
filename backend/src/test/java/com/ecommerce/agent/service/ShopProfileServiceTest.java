package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.entity.ShopProfile;
import com.ecommerce.agent.mapper.ShopProfileMapper;
import com.ecommerce.agent.shop.DataKind;
import com.ecommerce.agent.shop.ShopProfileType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShopProfileServiceTest {

    @Mock
    private ShopProfileMapper shopProfileMapper;

    @Mock
    private com.ecommerce.agent.mapper.UploadedFileMapper uploadedFileMapper;

    @Mock
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Mock
    private com.ecommerce.agent.config.AppProperties appProperties;

    @InjectMocks
    private ShopProfileService shopProfileService;

    @Test
    void ensureDefaultOwnShop_createsWhenMissing() {
        when(shopProfileMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        shopProfileService.ensureDefaultOwnShop(9L);
        ArgumentCaptor<ShopProfile> cap = ArgumentCaptor.forClass(ShopProfile.class);
        verify(shopProfileMapper).insert(cap.capture());
        assertEquals(ShopProfileType.OWN, cap.getValue().getProfileType());
        assertEquals(9L, cap.getValue().getUserId());
    }

    @Test
    void validateForUpload_rejectsKindMismatch() {
        ShopProfile shop = new ShopProfile();
        shop.setId(1L);
        shop.setUserId(2L);
        shop.setProfileType(ShopProfileType.COMPETITOR);
        when(shopProfileMapper.selectById(1L)).thenReturn(shop);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> shopProfileService.validateForUpload(2L, 1L, DataKind.OWN_ORDERS));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }
}
