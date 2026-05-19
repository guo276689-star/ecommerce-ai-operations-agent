package com.ecommerce.agent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.wechat")
public class WechatPayProperties {

    private boolean enabled;
    private String appId;
    private String mchId;
    private String apiV3Key;
    private String merchantSerialNo;
    private String privateKeyPath;
    private String notifyUrl;
}
