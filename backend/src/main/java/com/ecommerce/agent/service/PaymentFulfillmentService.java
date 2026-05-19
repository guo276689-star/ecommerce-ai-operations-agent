package com.ecommerce.agent.service;

import com.ecommerce.agent.config.RedisConfig;
import com.ecommerce.agent.entity.PaymentOrder;
import com.ecommerce.agent.entity.PlanProduct;
import com.ecommerce.agent.entity.Subscription;
import com.ecommerce.agent.mapper.PaymentOrderMapper;
import com.ecommerce.agent.mapper.SubscriptionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PaymentFulfillmentService {

    private final PaymentOrderMapper paymentOrderMapper;
    private final PlanProductService planProductService;
    private final CreditService creditService;
    private final PlanService planService;
    private final SubscriptionMapper subscriptionMapper;
    private final UserProfileService userProfileService;

    /**
     * @return true 表示本次完成发货；false 表示订单已处理（幂等）
     */
    @Transactional
    @CacheEvict(cacheNames = RedisConfig.CACHE_USER_INFO, key = "'user:info:' + #order.userId")
    public boolean fulfillPaidOrder(PaymentOrder order, String wxTransactionId) {
        if ("PAID".equals(order.getStatus())) {
            return false;
        }

        int updated = paymentOrderMapper.markPaidIfPending(order.getOrderNo(), wxTransactionId);
        if (updated == 0) {
            PaymentOrder fresh = paymentOrderMapper.selectByOrderNo(order.getOrderNo());
            if (fresh != null && "PAID".equals(fresh.getStatus())) {
                return false;
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "订单状态异常，无法完成支付履约");
        }

        PaymentOrder paid = paymentOrderMapper.selectByOrderNo(order.getOrderNo());
        if (paid == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "订单不存在");
        }

        PlanProduct product = planProductService.requireEnabled(paid.getProductId());
        Long userId = paid.getUserId();
        String type = product.getProductType();

        if ("CREDIT_PACK".equals(type)) {
            int credits = product.getCredits() != null ? product.getCredits() : paid.getCreditsGranted();
            creditService.addCredits(userId, credits, CreditService.BIZ_RECHARGE,
                    paid.getOrderNo(), "充值：" + product.getTitle());
        } else if ("PRO_MONTH".equals(type) || "PRO_YEAR".equals(type)) {
            int proDays = product.getProDays() != null ? product.getProDays() : 30;
            int dailyBonus = product.getDailyFreeBonus() != null ? product.getDailyFreeBonus() : 3;
            planService.activatePro(userId, proDays, dailyBonus, paid.getOrderNo());
            int gift = product.getCredits() != null ? product.getCredits() : 0;
            if (gift > 0) {
                creditService.addCredits(userId, gift, CreditService.BIZ_GIFT,
                        paid.getOrderNo(), "开通 Pro 赠送积分");
            }
            recordSubscription(userId, product.getProductId(), proDays, paid.getOrderNo());
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "未知商品类型");
        }
        userProfileService.evictUserCache(userId);
        return true;
    }

    private void recordSubscription(Long userId, String planCode, int proDays, String orderNo) {
        LocalDateTime now = LocalDateTime.now();
        Subscription sub = new Subscription();
        sub.setUserId(userId);
        sub.setPlanCode(planCode);
        sub.setStartAt(now);
        sub.setExpireAt(now.plusDays(proDays));
        sub.setOrderNo(orderNo);
        sub.setCreatedAt(now);
        subscriptionMapper.insert(sub);
    }
}
