package com.kb.platform.service;

import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 基于 Redis 的简单限流：按"用户 + 动作 + 分钟"计数。
 * <p>Redis 不可用时不阻断业务（fail-open），只打日志。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimiter {

    private final StringRedisTemplate redisTemplate;

    public void check(Long userId, String action, int limitPerMinute) {
        try {
            String minute = String.valueOf(System.currentTimeMillis() / 60_000L);
            String key = "rate:" + action + ":" + userId + ":" + minute;
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, Duration.ofSeconds(70));
            }
            if (count != null && count > limitPerMinute) {
                throw new BusinessException(ResultCode.PARAM_ERROR,
                        "操作太频繁，每分钟最多 " + limitPerMinute + " 次，请稍后再试");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("限流检查失败（放行）: {}", e.getMessage());
        }
    }
}
