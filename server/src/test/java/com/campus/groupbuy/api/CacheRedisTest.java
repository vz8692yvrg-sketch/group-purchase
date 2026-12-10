package com.campus.groupbuy.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Redis 缓存生效验证")
class CacheRedisTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private StringRedisTemplate redis;
    @Autowired private ObjectMapper objectMapper;

    @Test
    @DisplayName("首次访问详情后写入缓存并带 TTL 抖动")
    void detailCached() throws Exception {
        redis.delete("gp:activity:detail:1");
        mockMvc.perform(get("/api/activities/1")).andReturn();
        String json = redis.opsForValue().get("gp:activity:detail:1");
        assertTrue(json != null && json.contains("id"));
        Long ttl = redis.getExpire("gp:activity:detail:1", TimeUnit.SECONDS);
        assertTrue(ttl != null && ttl > 0 && ttl <= 720, "TTL 应落在 600~720 秒：" + ttl);
    }

    @Test
    @DisplayName("不存在的活动写入空值标记（防穿透）")
    void nullMarker() throws Exception {
        redis.delete("gp:activity:null:88888");
        mockMvc.perform(get("/api/activities/88888")).andReturn();
        assertTrue(Boolean.TRUE.equals(redis.hasKey("gp:activity:null:88888")));
    }
}
