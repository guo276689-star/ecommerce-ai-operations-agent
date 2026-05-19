package com.ecommerce.agent.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * 分析结果 Redis 缓存（RedisTemplate 示例，TTL 1 小时）。
 */
@Service
@RequiredArgsConstructor
public class AnalysisCacheService {

    private static final String KEY_PREFIX = "analysis:result:";
    private static final Duration TTL = Duration.ofHours(1);

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public Optional<Map<String, Object>> get(Long fileId) {
        String json = redisTemplate.opsForValue().get(KEY_PREFIX + fileId);
        if (json == null || json.isBlank()) {
            return Optional.empty();
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = objectMapper.readValue(json, Map.class);
            return Optional.of(map);
        } catch (JsonProcessingException e) {
            redisTemplate.delete(KEY_PREFIX + fileId);
            return Optional.empty();
        }
    }

    public void put(Long fileId, Map<String, Object> result) {
        try {
            String json = objectMapper.writeValueAsString(result);
            redisTemplate.opsForValue().set(KEY_PREFIX + fileId, json, TTL);
        } catch (JsonProcessingException ignored) {
            // 缓存失败不影响主流程
        }
    }

    public void evict(Long fileId) {
        redisTemplate.delete(KEY_PREFIX + fileId);
    }
}
