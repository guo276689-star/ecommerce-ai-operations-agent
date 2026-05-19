package com.ecommerce.agent.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI ecommerceAgentOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("AI 电商运营分析 Agent API")
                        .description("AI 驱动的电商运营数据分析平台，支持文件上传、AI 分析、报告生成、自动日报等功能")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("E-Commerce AI Team")));
    }
}
