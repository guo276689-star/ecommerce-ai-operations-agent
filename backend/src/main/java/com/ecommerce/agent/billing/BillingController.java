package com.ecommerce.agent.billing;

import com.ecommerce.agent.annotation.RateLimit;
import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.dto.CreateOrderRequest;
import com.ecommerce.agent.dto.admin.RedeemCodeRequest;
import com.ecommerce.agent.service.BillingService;
import com.ecommerce.agent.service.CreditService;
import com.ecommerce.agent.service.PaymentOrderService;
import com.ecommerce.agent.service.PlanProductService;
import com.ecommerce.agent.service.RedemptionCodeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/billing")
@RequiredArgsConstructor
public class BillingController {

    private final PlanProductService planProductService;
    private final BillingService billingService;
    private final CreditService creditService;
    private final PaymentOrderService paymentOrderService;
    private final RedemptionCodeService redemptionCodeService;

    @GetMapping("/products")
    public ApiResponse<List<Map<String, Object>>> products() {
        return ApiResponse.ok(planProductService.listEnabled());
    }

    @GetMapping("/wallet")
    public ApiResponse<Map<String, Object>> wallet() {
        return ApiResponse.ok(billingService.getWallet(UserContext.getUserId()));
    }

    @GetMapping("/ledger")
    public ApiResponse<List<Map<String, Object>>> ledger(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(creditService.listLedger(UserContext.getUserId(), page, size));
    }

    @RateLimit(maxRequests = 10, windowSeconds = 60)
    @PostMapping("/orders")
    public ApiResponse<Map<String, Object>> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        return ApiResponse.ok(paymentOrderService.createOrder(request.getProductId()));
    }

    @GetMapping("/orders/{orderNo}")
    public ApiResponse<Map<String, Object>> getOrder(@PathVariable String orderNo) {
        return ApiResponse.ok(paymentOrderService.getOrder(orderNo));
    }

    @GetMapping("/orders/history")
    public ApiResponse<List<Map<String, Object>>> orderHistory() {
        return ApiResponse.ok(paymentOrderService.listHistory());
    }

    @RateLimit(maxRequests = 10, windowSeconds = 60)
    @PostMapping("/orders/{orderNo}/mock-pay")
    public ApiResponse<Map<String, Object>> mockPay(@PathVariable String orderNo) {
        return ApiResponse.ok(paymentOrderService.mockPay(orderNo));
    }

    @RateLimit(maxRequests = 20, windowSeconds = 60)
    @PostMapping("/redeem")
    public ApiResponse<Map<String, Object>> redeem(@Valid @RequestBody RedeemCodeRequest request) {
        int credits = redemptionCodeService.redeem(UserContext.getUserId(), request.getCode());
        return ApiResponse.ok(Map.of("creditsAdded", credits, "balance", creditService.getBalance(UserContext.getUserId())));
    }
}
