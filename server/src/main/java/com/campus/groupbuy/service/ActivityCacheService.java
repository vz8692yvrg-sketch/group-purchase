package com.campus.groupbuy.service;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.constant.RedisKeys;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.vo.ActivityVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 活动详情缓存（Cache-Aside）
 * 穿透：查不到时写 60s 空值缓存
 * 击穿：互斥重建，只允许一个线程回源
 * 雪崩：TTL 加 0~120s 随机抖动
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityCacheService {

    private static final long BASE_TTL_SECONDS = 600;
    private static final long JITTER_SECONDS = 120;

    private final StringRedisTemplate redis;
    private final GroupActivityMapper activityMapper;
    private final ObjectMapper objectMapper;

    public ActivityVO get(Long id) {
        String cacheKey = RedisKeys.activityDetail(id);
        String json = redis.opsForValue().get(cacheKey);
        if (json != null) {
            return parse(json);
        }
        if (Boolean.TRUE.equals(redis.hasKey(RedisKeys.activityNull(id)))) {
            throw new BizException(ResultCode.NOT_FOUND, "活动不存在");
        }
        String lockKey = RedisKeys.activityRebuildLock(id);
        Boolean locked = redis.opsForValue().setIfAbsent(lockKey, "1", Duration.ofSeconds(10));
        try {
            if (Boolean.TRUE.equals(locked)) {
                // 双重检查：可能在等锁期间别人已经回源
                String again = redis.opsForValue().get(cacheKey);
                if (again != null) {
                    return parse(again);
                }
                ActivityVO vo = activityMapper.selectVoById(id);
                // 回源计数：用于验证"缓存失效瞬间并发只回源一次"，压测与报告取数依据
                redis.opsForValue().increment(RedisKeys.activityRebuildMetric(id));
                if (vo == null) {
                    redis.opsForValue().set(RedisKeys.activityNull(id), "1", Duration.ofSeconds(60));
                    throw new BizException(ResultCode.NOT_FOUND, "活动不存在");
                }
                long ttl = BASE_TTL_SECONDS + ThreadLocalRandom.current().nextLong(JITTER_SECONDS);
                redis.opsForValue().set(cacheKey, toJson(vo), Duration.ofSeconds(ttl));
                log.debug("缓存回源 activityId={} ttl={}s", id, ttl);
                return vo;
            }
            // 没抢到锁：短暂等待后重读缓存，避免把压力全压到数据库
            Thread.sleep(50);
            String after = redis.opsForValue().get(cacheKey);
            if (after != null) {
                return parse(after);
            }
            ActivityVO vo = activityMapper.selectVoById(id);
            if (vo == null) {
                throw new BizException(ResultCode.NOT_FOUND, "活动不存在");
            }
            return vo;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BizException(ResultCode.SYSTEM_ERROR, "缓存回源被中断");
        } finally {
            if (Boolean.TRUE.equals(locked)) {
                redis.delete(lockKey);
            }
        }
    }

    public void evict(Long id) {
        redis.delete(RedisKeys.activityDetail(id));
    }

    private String toJson(ActivityVO vo) {
        try {
            return objectMapper.writeValueAsString(vo);
        } catch (Exception e) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "缓存序列化失败");
        }
    }

    private ActivityVO parse(String json) {
        try {
            return objectMapper.readValue(json, ActivityVO.class);
        } catch (Exception e) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "缓存反序列化失败");
        }
    }
}
