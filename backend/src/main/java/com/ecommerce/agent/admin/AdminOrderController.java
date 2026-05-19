package com.ecommerce.agent.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.entity.PaymentOrder;
import com.ecommerce.agent.mapper.PaymentOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final PaymentOrderMapper paymentOrderMapper;

    @GetMapping
    public ApiResponse<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {
        LambdaQueryWrapper<PaymentOrder> q = new LambdaQueryWrapper<PaymentOrder>()
                .orderByDesc(PaymentOrder::getCreatedAt);
        if (status != null && !status.isBlank()) {
            q.eq(PaymentOrder::getStatus, status);
        }
        Page<PaymentOrder> result = paymentOrderMapper.selectPage(new Page<>(page, size), q);
        List<Map<String, Object>> records = result.getRecords().stream().map(this::toMap).collect(Collectors.toList());
        Map<String, Object> out = new HashMap<>();
        out.put("total", result.getTotal());
        out.put("records", records);
        return ApiResponse.ok(out);
    }

    private Map<String, Object> toMap(PaymentOrder o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderNo", o.getOrderNo());
        m.put("userId", o.getUserId());
        m.put("productType", o.getProductType());
        m.put("productId", o.getProductId());
        m.put("amountFen", o.getAmountFen());
        m.put("creditsGranted", o.getCreditsGranted());
        m.put("status", o.getStatus());
        m.put("paidAt", o.getPaidAt() != null ? o.getPaidAt().toString() : null);
        m.put("createdAt", o.getCreatedAt() != null ? o.getCreatedAt().toString() : null);
        return m;
    }
}
