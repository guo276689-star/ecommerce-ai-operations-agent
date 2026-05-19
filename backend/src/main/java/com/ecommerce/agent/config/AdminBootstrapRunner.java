package com.ecommerce.agent.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.entity.User;
import com.ecommerce.agent.mapper.UserMapper;
import com.ecommerce.agent.service.CreditService;
import com.ecommerce.agent.service.PlanService;
import com.ecommerce.agent.user.UserRole;
import com.ecommerce.agent.user.UserStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
@Order(100)
@RequiredArgsConstructor
public class AdminBootstrapRunner implements ApplicationRunner {

    private final AppProperties appProperties;
    private final UserMapper userMapper;
    private final PlanService planService;
    private final CreditService creditService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public void run(ApplicationArguments args) {
        if (!appProperties.getAdmin().isBootstrapEnabled()) {
            return;
        }
        Long adminCount = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getRole, UserRole.ADMIN));
        String username = appProperties.getAdmin().getBootstrapUsername();
        String bootstrapPassword = appProperties.getAdmin().getBootstrapPassword();
        if (bootstrapPassword == null || bootstrapPassword.isBlank()) {
            log.warn("ADMIN_BOOTSTRAP_PASSWORD 为空，跳过管理员初始化");
            return;
        }
        if (adminCount != null && adminCount > 0) {
            if (appProperties.getAdmin().isBootstrapSyncPassword()) {
                syncBootstrapAdminPassword(username, bootstrapPassword);
            }
            return;
        }
        User existing = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (existing != null) {
            existing.setRole(UserRole.ADMIN);
            existing.setStatus(UserStatus.ACTIVE);
            existing.setPassword(passwordEncoder.encode(bootstrapPassword));
            userMapper.updateById(existing);
            log.info("已将用户 {} 提升为管理员并同步 .env 密码", username);
            return;
        }
        User admin = new User();
        admin.setUsername(username);
        admin.setPassword(passwordEncoder.encode(bootstrapPassword));
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin.setCreatedAt(LocalDateTime.now());
        userMapper.insert(admin);
        planService.initFreePlan(admin.getId());
        creditService.initWallet(admin.getId());
        log.warn("已创建初始管理员账号: {}（请尽快修改密码）", username);
    }

    private void syncBootstrapAdminPassword(String username, String bootstrapPassword) {
        User admin = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (admin == null || !UserRole.ADMIN.equals(admin.getRole())) {
            return;
        }
        admin.setPassword(passwordEncoder.encode(bootstrapPassword));
        userMapper.updateById(admin);
        log.info("已按 .env 同步管理员 {} 的登录密码", username);
    }
}
