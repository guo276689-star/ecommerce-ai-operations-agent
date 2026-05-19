package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.entity.PaymentOrder;
import com.ecommerce.agent.entity.PlanProduct;
import com.ecommerce.agent.mapper.PaymentOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaymentOrderService {

    private final PaymentOrderMapper paymentOrderMapper;
    private final PlanProductService planProductService;
    private final WechatPayService wechatPayService;
    private final PaymentFulfillmentService paymentFulfillmentService;

    @Transactional
    public Map<String, Object> createOrder(String productId) {
        Long userId = UserContext.getUserId();
        PlanProduct product = planProductService.requireEnabled(productId);

        String orderNo = "EC" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        PaymentOrder order = new PaymentOrder();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setProductType(product.getProductType());
        order.setProductId(productId);
        order.setAmountFen(product.getPriceFen());
        order.setCreditsGranted(product.getCredits() != null ? product.getCredits() : 0);
        order.setStatus("PENDING");
        order.setCreatedAt(LocalDateTime.now());
        paymentOrderMapper.insert(order);

        String codeUrl = wechatPayService.createNativePay(orderNo, product.getPriceFen(), product.getTitle());

        Map<String, Object> result = new HashMap<>();
        result.put("orderNo", orderNo);
        result.put("codeUrl", codeUrl);
        result.put("amountFen", product.getPriceFen());
        result.put("title", product.getTitle());
        result.put("mockPayEnabled", wechatPayService.isMockPayAvailable());
        return result;
    }

    public Map<String, Object> getOrder(String orderNo) {
        Long userId = UserContext.getUserId();
        PaymentOrder order = requireOrder(orderNo);
        if (!order.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权查看该订单");
        }
        return toOrderMap(order);
    }

    @Transactional
    public Map<String, Object> mockPay(String orderNo) {
        if (!wechatPayService.isMockPayAvailable()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "模拟支付未启用");
        }
        PaymentOrder order = requireOrder(orderNo);
        if (!order.getUserId().equals(UserContext.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权操作该订单");
        }
        if (!"PENDING".equals(order.getStatus())) {
            return toOrderMap(order);
        }
        paymentFulfillmentService.fulfillPaidOrder(order, "MOCK_" + orderNo);
        return toOrderMap(requireOrder(orderNo));
    }

    public List<Map<String, Object>> listHistory() {
        Long userId = UserContext.getUserId();
        List<PaymentOrder> orders = paymentOrderMapper.selectList(
                new LambdaQueryWrapper<PaymentOrder>()
                        .eq(PaymentOrder::getUserId, userId)
                        .orderByDesc(PaymentOrder::getCreatedAt)
                        .last("LIMIT 50"));
        return orders.stream().map(this::toOrderMap).collect(Collectors.toList());
    }

    public PaymentOrder requireOrder(String orderNo) {
        PaymentOrder order = paymentOrderMapper.selectOne(
                new LambdaQueryWrapper<PaymentOrder>().eq(PaymentOrder::getOrderNo, orderNo));
        if (order == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        return order;
    }

    private Map<String, Object> toOrderMap(PaymentOrder order) {
        Map<String, Object> m = new HashMap<>();
        m.put("orderNo", order.getOrderNo());
        m.put("productId", order.getProductId());
        m.put("productType", order.getProductType());
        m.put("amountFen", order.getAmountFen());
        m.put("status", order.getStatus());
        m.put("paidAt", order.getPaidAt() != null ? order.getPaidAt().toString() : null);
        m.put("createdAt", order.getCreatedAt() != null ? order.getCreatedAt().toString() : null);
        return m;
    }
}
