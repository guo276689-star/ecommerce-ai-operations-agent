package com.ecommerce.agent;

import com.ecommerce.agent.config.DotenvLoader;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.ecommerce.agent.mapper")
@EnableScheduling
public class EcommerceAgentApplication {

    public static void main(String[] args) {
        DotenvLoader.load();
        SpringApplication.run(EcommerceAgentApplication.class, args);
    }
}
