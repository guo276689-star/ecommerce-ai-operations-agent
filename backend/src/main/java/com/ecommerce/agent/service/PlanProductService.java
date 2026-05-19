package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.entity.PlanProduct;
import com.ecommerce.agent.mapper.PlanProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlanProductService {

    private final PlanProductMapper planProductMapper;

    public List<Map<String, Object>> listEnabled() {
        List<PlanProduct> products = planProductMapper.selectList(
                new LambdaQueryWrapper<PlanProduct>()
                        .eq(PlanProduct::getEnabled, true)
                        .orderByAsc(PlanProduct::getSortOrder));
        return products.stream().map(this::toMap).collect(Collectors.toList());
    }

    public PlanProduct requireEnabled(String productId) {
        PlanProduct product = planProductMapper.selectById(productId);
        if (product == null || !Boolean.TRUE.equals(product.getEnabled())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "商品不存在或已下架");
        }
        return product;
    }

    private Map<String, Object> toMap(PlanProduct p) {
        Map<String, Object> m = new HashMap<>();
        m.put("productId", p.getProductId());
        m.put("productType", p.getProductType());
        m.put("title", p.getTitle());
        m.put("priceFen", p.getPriceFen());
        m.put("priceYuan", String.format("%.2f", p.getPriceFen() / 100.0));
        m.put("credits", p.getCredits());
        m.put("proDays", p.getProDays());
        m.put("dailyFreeBonus", p.getDailyFreeBonus());
        return m;
    }
}
