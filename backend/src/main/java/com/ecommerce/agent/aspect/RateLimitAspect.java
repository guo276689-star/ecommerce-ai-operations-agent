package com.ecommerce.agent.aspect;

import com.ecommerce.agent.annotation.RateLimit;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private static final String RATE_LIMIT_PREFIX = "rate:";

    private final RedisTemplate<String, String> redisTemplate;

    @Around("@annotation(limit)")
    public Object checkRateLimit(ProceedingJoinPoint joinPoint, RateLimit limit) throws Throwable {
        String key = resolveKey(joinPoint, limit);
        String redisKey = RATE_LIMIT_PREFIX + key;

        Long count = redisTemplate.opsForValue().increment(redisKey);
        if (count != null) {
            if (count == 1L) {
                redisTemplate.expire(redisKey, Duration.ofSeconds(limit.windowSeconds()));
            }
            if (count > limit.maxRequests()) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "请求过于频繁，请 " + limit.windowSeconds() + " 秒后重试");
            }
        }

        return joinPoint.proceed();
    }

    private String resolveKey(ProceedingJoinPoint joinPoint, RateLimit limit) {
        if (!limit.key().isBlank()) {
            return limit.key();
        }
        String ip = "unknown";
        String endpoint = joinPoint.getSignature().toShortString();
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                String xff = request.getHeader("X-Forwarded-For");
                if (xff != null && !xff.isBlank()) {
                    ip = xff.split(",")[0].trim();
                } else {
                    ip = request.getRemoteAddr();
                }
                endpoint = request.getMethod() + ":" + request.getRequestURI();
            }
        } catch (Exception ignored) {
        }
        return ip + ":" + endpoint;
    }
}
