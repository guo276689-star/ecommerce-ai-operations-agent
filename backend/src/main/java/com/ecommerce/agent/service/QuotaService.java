package com.ecommerce.agent.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Service
@RequiredArgsConstructor
public class QuotaService {

    private static final String QUOTA_KEY_PREFIX = "quota:";

    private final RedisTemplate<String, String> redisTemplate;
    private final PlanService planService;

    public void consumeQuota(Long userId) {
        String key = quotaKey(userId);
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redisTemplate.expire(key, secondsUntilMidnight());
        }
        planService.syncUsedToday(userId, count != null ? count.intValue() : 1);
    }

    public void refundOne(Long userId) {
        String key = quotaKey(userId);
        String val = redisTemplate.opsForValue().get(key);
        int used = 0;
        if (val != null) {
            try {
                used = Integer.parseInt(val);
            } catch (NumberFormatException ignored) {
                used = 0;
            }
        }
        if (used > 0) {
            redisTemplate.opsForValue().set(key, String.valueOf(used - 1), secondsUntilMidnight());
            planService.syncUsedToday(userId, used - 1);
        }
    }

    public int getRemaining(Long userId) {
        int limit = planService.getDailyFreeQuota(userId);
        return Math.max(0, limit - getUsedToday(userId));
    }

    public int getUsedToday(Long userId) {
        String val = redisTemplate.opsForValue().get(quotaKey(userId));
        if (val != null) {
            try {
                return Integer.parseInt(val);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return planService.getUsedTodayFromDb(userId);
    }

    private String quotaKey(Long userId) {
        return QUOTA_KEY_PREFIX + userId + ":" + LocalDate.now();
    }

    private Duration secondsUntilMidnight() {
        LocalDateTime midnight = LocalDate.now().plusDays(1).atTime(LocalTime.MIDNIGHT);
        long seconds = Duration.between(LocalDateTime.now(), midnight).getSeconds();
        return Duration.ofSeconds(Math.max(seconds, 60));
    }
}
