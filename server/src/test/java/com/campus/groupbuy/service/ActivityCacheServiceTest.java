package com.campus.groupbuy.service;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.vo.ActivityVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("活动缓存：穿透/击穿/雪崩")
class ActivityCacheServiceTest {

    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOps;
    @Mock private GroupActivityMapper activityMapper;

    private ActivityCacheService cacheService;

    @BeforeEach
    void setUp() {
        cacheService = new ActivityCacheService(redis, activityMapper,
                new ObjectMapper().findAndRegisterModules());
        when(redis.opsForValue()).thenReturn(valueOps);
    }

    @Test
    @DisplayName("命中缓存时不查数据库")
    void hitCache() throws Exception {
        ActivityVO vo = new ActivityVO();
        vo.setId(1L);
        vo.setProductName("本地小青菜");
        when(valueOps.get("gp:activity:detail:1"))
                .thenReturn(new ObjectMapper().findAndRegisterModules().writeValueAsString(vo));

        ActivityVO got = cacheService.get(1L);
        assertEquals("本地小青菜", got.getProductName());
        verify(activityMapper, never()).selectVoById(anyLong());
    }

    @Test
    @DisplayName("不存在的活动写空值标记，防穿透")
    void nullCache() {
        when(valueOps.get(anyString())).thenReturn(null);
        when(redis.hasKey("gp:activity:null:99")).thenReturn(false);
        when(valueOps.setIfAbsent(eq("gp:activity:lock:99"), anyString(), any(Duration.class))).thenReturn(true);
        when(activityMapper.selectVoById(99L)).thenReturn(null);

        BizException e = assertThrows(BizException.class, () -> cacheService.get(99L));
        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getCode());
        verify(valueOps).set(eq("gp:activity:null:99"), anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("已有空值标记直接返回，不再回源")
    void nullMarkerHit() {
        when(redis.hasKey("gp:activity:null:99")).thenReturn(true);
        assertThrows(BizException.class, () -> cacheService.get(99L));
        verify(activityMapper, never()).selectVoById(anyLong());
    }
}
