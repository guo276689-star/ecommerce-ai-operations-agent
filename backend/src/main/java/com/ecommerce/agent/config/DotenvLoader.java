package com.ecommerce.agent.config;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Slf4j
public final class DotenvLoader {

    private DotenvLoader() {
    }

    public static void load() {
        Path envFile = findEnvFile();
        if (envFile == null) {
            log.warn("未找到 .env，使用 application.yml 默认配置");
            return;
        }
        try {
            Files.lines(envFile)
                    .map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .forEach(line -> {
                        int idx = line.indexOf('=');
                        if (idx > 0) {
                            String key = line.substring(0, idx).trim();
                            String value = line.substring(idx + 1).trim();
                            if (System.getenv(key) == null) {
                                System.setProperty(key, value);
                            }
                            // 同步 Spring 松散绑定键，确保 app.mail.enabled 等能读到
                            if ("MAIL_ENABLED".equals(key) && System.getenv("APP_MAIL_ENABLED") == null) {
                                System.setProperty("app.mail.enabled", value);
                            }
                            syncSpringProperty(key, value);
                        }
                    });
            log.info("已加载 .env: {}", envFile.toAbsolutePath());
        } catch (IOException e) {
            log.warn("加载 .env 失败: {}", e.getMessage());
        }
    }

    private static void syncSpringProperty(String key, String value) {
        switch (key) {
            case "ADMIN_BOOTSTRAP_ENABLED" -> System.setProperty("app.admin.bootstrap-enabled", value);
            case "ADMIN_BOOTSTRAP_USERNAME" -> System.setProperty("app.admin.bootstrap-username", value);
            case "ADMIN_BOOTSTRAP_PASSWORD" -> System.setProperty("app.admin.bootstrap-password", value);
            case "ADMIN_BOOTSTRAP_SYNC_PASSWORD" -> System.setProperty("app.admin.bootstrap-sync-password", value);
            default -> { }
        }
    }

    private static Path findEnvFile() {
        List<Path> candidates = List.of(
                Path.of("..", ".env"),
                Path.of(".env"),
                Path.of("D:/比赛/项目/项目二/E-Commerce AI Operations Agent/.env")
        );
        for (Path p : candidates) {
            if (Files.isRegularFile(p)) {
                return p.toAbsolutePath().normalize();
            }
        }
        return null;
    }
}
