package com.ecommerce.agent.billing;

import com.ecommerce.agent.config.WechatPayProperties;
import com.ecommerce.agent.entity.PaymentOrder;
import com.ecommerce.agent.service.PaymentFulfillmentService;
import com.ecommerce.agent.service.PaymentOrderService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wechat.pay.java.core.RSAAutoCertificateConfig;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/billing/wechat")
public class WechatPayController {

    private final PaymentOrderService paymentOrderService;
    private final PaymentFulfillmentService paymentFulfillmentService;
    private final WechatPayProperties wechatProps;
    private final ObjectMapper objectMapper;
    private volatile RSAAutoCertificateConfig rsaConfig;

    public WechatPayController(PaymentOrderService paymentOrderService,
                               PaymentFulfillmentService paymentFulfillmentService,
                               WechatPayProperties wechatProps,
                               ObjectMapper objectMapper) {
        this.paymentOrderService = paymentOrderService;
        this.paymentFulfillmentService = paymentFulfillmentService;
        this.wechatProps = wechatProps;
        this.objectMapper = objectMapper;
    }

    /**
     * 微信支付结果回调（v3）。
     * 验签 + AEAD_AES_256_GCM 解密。
     * WECHAT_PAY_ENABLED=false 时拒绝所有请求。
     */
    @PostMapping("/notify")
    public ResponseEntity<Map<String, String>> notify(HttpServletRequest request) {
        if (!wechatProps.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "微信支付未启用，回调接口不可用");
        }

        try {
            String body = readBody(request);
            verifySignature(request, body);

            JsonNode notifyData = objectMapper.readTree(body);
            String eventType = notifyData.path("event_type").asText("");
            if (!"TRANSACTION.SUCCESS".equals(eventType)) {
                log.info("忽略非支付成功回调 event_type={}", eventType);
                return successIgnored();
            }

            JsonNode resource = notifyData.path("resource");
            String ciphertext = resource.path("ciphertext").asText();
            String associatedData = resource.path("associated_data").asText();
            String nonce = resource.path("nonce").asText();

            String decrypted = decryptAesGcm(ciphertext, associatedData, nonce);
            JsonNode txData = objectMapper.readTree(decrypted);

            String tradeState = txData.path("trade_state").asText("");
            if (!"SUCCESS".equals(tradeState)) {
                log.info("忽略非 SUCCESS 交易状态 trade_state={}", tradeState);
                return successIgnored();
            }

            String orderNo = txData.path("out_trade_no").asText();
            String wxTransactionId = txData.path("transaction_id").asText();

            if (orderNo.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "回调缺少 out_trade_no");
            }

            PaymentOrder order = paymentOrderService.requireOrder(orderNo);
            int paidFen = txData.path("amount").path("total").asInt(-1);
            if (paidFen < 0 || !order.getAmountFen().equals(paidFen)) {
                log.warn("支付金额不匹配 orderNo={} expected={} actual={}",
                        orderNo, order.getAmountFen(), paidFen);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "支付金额与订单不符");
            }

            boolean fulfilled = paymentFulfillmentService.fulfillPaidOrder(order, wxTransactionId);
            if (fulfilled) {
                log.info("微信支付回调发货成功 orderNo={} txId={}", orderNo, wxTransactionId);
            } else {
                log.info("微信支付回调幂等跳过（已发货）orderNo={} txId={}", orderNo, wxTransactionId);
            }

            return ResponseEntity.ok(Map.of("code", "SUCCESS", "message", "成功"));
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("微信支付回调验签/解密失败: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "回调验证失败: " + e.getMessage());
        }
    }

    private void verifySignature(HttpServletRequest request, String body) throws Exception {
        String timestamp = request.getHeader("Wechatpay-Timestamp");
        String nonce = request.getHeader("Wechatpay-Nonce");
        String signature = request.getHeader("Wechatpay-Signature");
        String serialNo = request.getHeader("Wechatpay-Serial");

        if (timestamp == null || nonce == null || signature == null || serialNo == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少签名头");
        }

        RSAAutoCertificateConfig config = getRsaConfig();
        String message = timestamp + "\n" + nonce + "\n" + body + "\n";
        boolean ok = config.createVerifier().verify(serialNo, message, signature);
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "签名验证失败");
        }
        log.debug("微信回调签名验证通过 serial={}", serialNo);
    }

    private String decryptAesGcm(String ciphertext, String associatedData, String nonce) throws Exception {
        byte[] keyBytes = wechatProps.getApiV3Key().getBytes(StandardCharsets.UTF_8);
        SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");
        GCMParameterSpec gcmSpec = new GCMParameterSpec(128, nonce.getBytes(StandardCharsets.UTF_8));
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec);
        if (associatedData != null && !associatedData.isEmpty()) {
            cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
        }
        byte[] decrypted = cipher.doFinal(Base64.getDecoder().decode(ciphertext));
        return new String(decrypted, StandardCharsets.UTF_8);
    }

    private static ResponseEntity<Map<String, String>> successIgnored() {
        return ResponseEntity.ok(Map.of("code", "SUCCESS", "message", "IGNORED"));
    }

    private String readBody(HttpServletRequest request) throws Exception {
        try (BufferedReader reader = request.getReader()) {
            return reader.lines().collect(Collectors.joining());
        }
    }

    private RSAAutoCertificateConfig getRsaConfig() {
        if (rsaConfig == null) {
            synchronized (this) {
                if (rsaConfig == null) {
                    Path keyPath = Path.of(wechatProps.getPrivateKeyPath());
                    if (!Files.isRegularFile(keyPath)) {
                        throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                                "微信商户私钥文件不存在: " + wechatProps.getPrivateKeyPath());
                    }
                    rsaConfig = new RSAAutoCertificateConfig.Builder()
                            .merchantId(wechatProps.getMchId())
                            .privateKeyFromPath(wechatProps.getPrivateKeyPath())
                            .merchantSerialNumber(wechatProps.getMerchantSerialNo())
                            .apiV3Key(wechatProps.getApiV3Key())
                            .build();
                }
            }
        }
        return rsaConfig;
    }
}
