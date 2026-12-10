package com.campus.groupbuy.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;

/**
 * Lua 脚本：库存预扣、滑动窗口限流
 * 用 Lua 的意义：多条命令在 Redis 单线程内原子执行，避免"查完再减"的竞态
 */
@Configuration
public class RedisScriptConfig {

    /**
     * 库存预扣
     * KEYS[1] 库存 key；ARGV[1] 扣减数量
     * 返回 -1：未预热；0：库存不足；1：扣减成功
     */
    @Bean("stockDeductScript")
    public RedisScript<Long> stockDeductScript() {
        String lua = """
                local stock = redis.call('GET', KEYS[1])
                if not stock then
                    return -1
                end
                if tonumber(stock) < tonumber(ARGV[1]) then
                    return 0
                end
                redis.call('DECRBY', KEYS[1], ARGV[1])
                return 1
                """;
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptText(lua);
        script.setResultType(Long.class);
        return script;
    }

    /**
     * 滑动窗口限流
     * KEYS[1] 限流 key；ARGV[1] 当前时间戳(ms)；ARGV[2] 窗口(ms)；ARGV[3] 阈值
     * 返回 1：放行；0：限流
     */
    @Bean("rateLimitScript")
    public RedisScript<Long> rateLimitScript() {
        String lua = """
                local key = KEYS[1]
                local now = tonumber(ARGV[1])
                local window = tonumber(ARGV[2])
                local limit = tonumber(ARGV[3])
                redis.call('ZREMRANGEBYSCORE', key, 0, now - window)
                local count = redis.call('ZCARD', key)
                if count >= limit then
                    return 0
                end
                redis.call('ZADD', key, now, now .. '-' .. math.random(1000000))
                redis.call('PEXPIRE', key, window)
                return 1
                """;
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptText(lua);
        script.setResultType(Long.class);
        return script;
    }
}
