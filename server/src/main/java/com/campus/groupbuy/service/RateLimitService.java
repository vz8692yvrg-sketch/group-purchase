package com.campus.groupbuy.service;

import com.campus.groupbuy.constant.RedisKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 基于 Redis + Lua 的滑动窗口限流：默认 1 秒内同一用户最多 5 次下单请求
 */
@Service
@RequiredArgsConstructor
public class RateLimitService {

    private static final long WINDOW_MS = 1000L;
    private static final long LIMIT = 5L;

    private final StringRedisTemplate redis;
    @Qualifier("rateLimitScript")
    private final RedisScript<Long> rateLimitScript;

    public boolean tryAcquire(Long userId) {
        Long r = redis.execute(rateLimitScript,
                List.of(RedisKeys.orderRateLimit(userId)),
                String.valueOf(System.currentTimeMillis()),
                String.valueOf(WINDOW_MS),
                String.valueOf(LIMIT));
        return r != null && r == 1L;
    }
}
