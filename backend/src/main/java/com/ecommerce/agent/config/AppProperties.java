package com.ecommerce.agent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Admin admin = new Admin();
    private String uploadDir = "D:/ecommerce-agent-data/uploads";
    private String aiServiceUrl = "http://localhost:8000";

    @Data
    public static class Jwt {
        private String secret;
        private int expirationDays = 7;
    }

    @Data
    public static class Admin {
        private boolean bootstrapEnabled = true;
        private String bootstrapUsername = "admin";
        private String bootstrapPassword = "Admin@12345";
        /** 启动时若管理员已存在，是否用 .env 密码覆盖（便于本地开发对齐配置） */
        private boolean bootstrapSyncPassword = true;
    }
}
