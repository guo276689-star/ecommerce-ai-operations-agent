package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.config.RedisConfig;
import com.ecommerce.agent.entity.User;
import com.ecommerce.agent.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserProfileService {

    private final UserMapper userMapper;
    private final PlanService planService;
    private final QuotaService quotaService;
    private final CreditService creditService;

    @Cacheable(cacheNames = RedisConfig.CACHE_USER_INFO, key = "'user:info:' + #userId")
    public Map<String, Object> getUserInfo(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("userId", user.getId());
        info.put("username", user.getUsername());
        info.put("email", user.getEmail());
        info.put("createdAt", user.getCreatedAt());
        info.putAll(planService.getPlanInfo(userId));
        int remaining = quotaService.getRemaining(userId);
        info.put("remaining", remaining);
        creditService.initWallet(userId);
        info.put("balance", creditService.getBalance(userId));
        info.put("freeRemaining", remaining);
        info.put("freeTotal", planService.getDailyFreeQuota(userId));
        return info;
    }

    @CacheEvict(cacheNames = RedisConfig.CACHE_USER_INFO, key = "'user:info:' + #userId")
    public void evictUserCache(Long userId) {
        // 注解驱动清除 user:info:{userId}
    }
}
