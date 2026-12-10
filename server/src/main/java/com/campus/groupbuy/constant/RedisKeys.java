package com.campus.groupbuy.constant;

/**
 * Redis key 统一管理：命名规范 gp:业务:子类:主键，便于排查与清理
 */
public final class RedisKeys {

    private static final String PREFIX = "gp:";

    private RedisKeys() {
    }

    /** 活动剩余库存，String，TTL 2h */
    public static String activityStock(Long activityId) {
        return PREFIX + "activity:stock:" + activityId;
    }

    /** 活动详情缓存（Cache-Aside），TTL 10min + 抖动 */
    public static String activityDetail(Long activityId) {
        return PREFIX + "activity:detail:" + activityId;
    }

    /** 空值缓存，防缓存穿透，TTL 60s */
    public static String activityNull(Long activityId) {
        return PREFIX + "activity:null:" + activityId;
    }

    /** 缓存重建互斥锁，防击穿，TTL 10s */
    public static String activityRebuildLock(Long activityId) {
        return PREFIX + "activity:lock:" + activityId;
    }

    /** 已参团用户集合，用于一人一单快速拦截 */
    public static String activityBuyers(Long activityId) {
        return PREFIX + "activity:buyers:" + activityId;
    }

    /** 下单接口限流，ZSet 滑动窗口 */
    public static String orderRateLimit(Long userId) {
        return PREFIX + "limit:order:" + userId;
    }

    /** 缓存回源次数计数，用于验证击穿保护效果 */
    public static String activityRebuildMetric(Long activityId) {
        return PREFIX + "metric:rebuild:" + activityId;
    }
}
