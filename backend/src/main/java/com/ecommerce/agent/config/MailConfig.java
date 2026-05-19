package com.ecommerce.agent.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class MailConfig {
    // 启用 app.mail.enabled=true 时 Spring Boot 自动配置 JavaMailSender
}
