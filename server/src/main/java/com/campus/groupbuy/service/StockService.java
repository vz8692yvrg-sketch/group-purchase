package com.campus.groupbuy.service;

import com.campus.groupbuy.constant.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * Redis 层库存：预扣（Lua 原子）、回补、预热、一人一单标记
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockService {

    private final StringRedisTemplate redis;
    @Qualifier("stockDeductScript")
    private final RedisScript<Long> stockDeductScript;

    /** 预热：把数据库剩余库存写入 Redis，TTL 2 小时 */
    public void warmUp(Long activityId, int remainStock) {
        redis.opsForValue().set(RedisKeys.activityStock(activityId),
                String.valueOf(remainStock), Duration.ofHours(2));
        redis.opsForSet().getOperations().expire(RedisKeys.activityBuyers(activityId), Duration.ofHours(2));
    }

    /**
     * 预扣库存
     * @return -1 未预热，0 库存不足，1 成功
     */
    public long tryDeduct(Long activityId, int quantity) {
        Long result = redis.execute(stockDeductScript,
                List.of(RedisKeys.activityStock(activityId)), String.valueOf(quantity));
        return result == null ? -1 : result;
    }

    /** 回补（下单失败、取消订单、退款） */
    public void rollback(Long activityId, int quantity) {
        String key = RedisKeys.activityStock(activityId);
        if (Boolean.TRUE.equals(redis.hasKey(key))) {
            redis.opsForValue().increment(key, quantity);
        }
    }

    /** 一人一单标记：返回 true 表示首次参团；集合首次写入时补上 TTL，避免长期占用内存 */
    public boolean markBuyer(Long activityId, Long userId) {
        String key = RedisKeys.activityBuyers(activityId);
        Long added = redis.opsForSet().add(key, String.valueOf(userId));
        if (added != null && added > 0) {
            redis.expire(key, Duration.ofHours(2));
        }
        return added != null && added > 0;
    }

    public void unmarkBuyer(Long activityId, Long userId) {
        redis.opsForSet().remove(RedisKeys.activityBuyers(activityId), String.valueOf(userId));
    }

    public int currentStock(Long activityId) {
        String v = redis.opsForValue().get(RedisKeys.activityStock(activityId));
        return v == null ? -1 : Integer.parseInt(v);
    }
}
