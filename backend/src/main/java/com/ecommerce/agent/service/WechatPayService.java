package com.ecommerce.agent.service;

import com.ecommerce.agent.config.BillingProperties;
import com.ecommerce.agent.config.WechatPayProperties;
import com.ecommerce.agent.entity.PaymentOrder;
import com.wechat.pay.java.core.Config;
import com.wechat.pay.java.core.RSAAutoCertificateConfig;
import com.wechat.pay.java.service.payments.nativepay.NativePayService;
import com.wechat.pay.java.service.payments.nativepay.model.Amount;
import com.wechat.pay.java.service.payments.nativepay.model.PrepayRequest;
import com.wechat.pay.java.service.payments.nativepay.model.PrepayResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;

@Slf4j
@Service
public class WechatPayService {

    private final WechatPayProperties wechatProps;
    private final BillingProperties billingProperties;
    private volatile NativePayService nativePayService;

    public WechatPayService(WechatPayProperties wechatProps, BillingProperties billingProperties) {
        this.wechatProps = wechatProps;
        this.billingProperties = billingProperties;
    }

    public String createNativePay(String orderNo, int amountFen, String description) {
        if (!wechatProps.isEnabled()) {
            return "weixin://wxpay/bizpayurl?pr=MOCK_" + orderNo;
        }
        try {
            PrepayRequest request = new PrepayRequest();
            request.setAppid(wechatProps.getAppId());
            request.setMchid(wechatProps.getMchId());
            request.setDescription(description);
            request.setOutTradeNo(orderNo);
            request.setNotifyUrl(wechatProps.getNotifyUrl());
            Amount amount = new Amount();
            amount.setTotal(amountFen);
            amount.setCurrency("CNY");
            request.setAmount(amount);
            PrepayResponse response = getNativePayService().prepay(request);
            return response.getCodeUrl();
        } catch (Exception e) {
            log.error("微信 Native 下单失败: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "微信支付下单失败: " + e.getMessage());
        }
    }

    public boolean isMockPayAvailable() {
        return !wechatProps.isEnabled() && billingProperties.isMockPayEnabled();
    }

    public void handleNotify(PaymentOrder order, String transactionId) {
        // 回调验签由 Controller 层完成；此处仅做业务履约入口
        log.info("处理微信支付回调 orderNo={} txId={}", order.getOrderNo(), transactionId);
    }

    private NativePayService getNativePayService() {
        if (nativePayService == null) {
            synchronized (this) {
                if (nativePayService == null) {
                    nativePayService = new NativePayService.Builder()
                            .config(buildConfig())
                            .build();
                }
            }
        }
        return nativePayService;
    }

    private Config buildConfig() {
        Path keyPath = Path.of(wechatProps.getPrivateKeyPath());
        if (!Files.isRegularFile(keyPath)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "微信商户私钥文件不存在: " + wechatProps.getPrivateKeyPath());
        }
        return new RSAAutoCertificateConfig.Builder()
                .merchantId(wechatProps.getMchId())
                .privateKeyFromPath(wechatProps.getPrivateKeyPath())
                .merchantSerialNumber(wechatProps.getMerchantSerialNo())
                .apiV3Key(wechatProps.getApiV3Key())
                .build();
    }
}
