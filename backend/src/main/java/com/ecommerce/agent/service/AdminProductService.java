package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.dto.admin.ProductUpsertRequest;
import com.ecommerce.agent.entity.PlanProduct;
import com.ecommerce.agent.mapper.PlanProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminProductService {

    private final PlanProductMapper planProductMapper;
    private final AdminAuditService adminAuditService;

    public List<Map<String, Object>> listAll() {
        return planProductMapper.selectList(
                        new LambdaQueryWrapper<PlanProduct>().orderByAsc(PlanProduct::getSortOrder))
                .stream()
                .map(this::toAdminMap)
                .collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> create(ProductUpsertRequest req) {
        if (planProductMapper.selectById(req.getProductId()) != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "商品 ID 已存在");
        }
        PlanProduct product = fromRequest(req);
        if (product.getEnabled() == null) {
            product.setEnabled(true);
        }
        if (product.getSortOrder() == null) {
            product.setSortOrder(0);
        }
        planProductMapper.insert(product);
        adminAuditService.log("PRODUCT_CREATE", "PRODUCT", product.getProductId(), req);
        return toAdminMap(product);
    }

    @Transactional
    public Map<String, Object> update(String productId, ProductUpsertRequest req) {
        requireProduct(productId);
        if (!productId.equals(req.getProductId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "商品 ID 不可修改");
        }
        PlanProduct product = fromRequest(req);
        planProductMapper.updateById(product);
        adminAuditService.log("PRODUCT_UPDATE", "PRODUCT", productId, req);
        return toAdminMap(planProductMapper.selectById(productId));
    }

    @Transactional
    public void setEnabled(String productId, boolean enabled) {
        PlanProduct product = requireProduct(productId);
        product.setEnabled(enabled);
        planProductMapper.updateById(product);
        adminAuditService.log(enabled ? "PRODUCT_ENABLE" : "PRODUCT_DISABLE", "PRODUCT", productId, null);
    }

    private PlanProduct requireProduct(String productId) {
        PlanProduct product = planProductMapper.selectById(productId);
        if (product == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在");
        }
        return product;
    }

    private static PlanProduct fromRequest(ProductUpsertRequest req) {
        PlanProduct p = new PlanProduct();
        p.setProductId(req.getProductId());
        p.setProductType(req.getProductType());
        p.setTitle(req.getTitle());
        p.setPriceFen(req.getPriceFen());
        p.setCredits(req.getCredits() != null ? req.getCredits() : 0);
        p.setProDays(req.getProDays() != null ? req.getProDays() : 0);
        p.setDailyFreeBonus(req.getDailyFreeBonus() != null ? req.getDailyFreeBonus() : 0);
        p.setEnabled(req.getEnabled());
        p.setSortOrder(req.getSortOrder());
        return p;
    }

    private Map<String, Object> toAdminMap(PlanProduct p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("productId", p.getProductId());
        m.put("productType", p.getProductType());
        m.put("title", p.getTitle());
        m.put("priceFen", p.getPriceFen());
        m.put("priceYuan", String.format("%.2f", p.getPriceFen() / 100.0));
        m.put("credits", p.getCredits());
        m.put("proDays", p.getProDays());
        m.put("dailyFreeBonus", p.getDailyFreeBonus());
        m.put("enabled", p.getEnabled());
        m.put("sortOrder", p.getSortOrder());
        return m;
    }
}
