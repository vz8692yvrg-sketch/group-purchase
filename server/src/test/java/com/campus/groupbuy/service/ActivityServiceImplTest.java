package com.campus.groupbuy.service;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.ActivityCreateRequest;
import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.entity.PickupPoint;
import com.campus.groupbuy.entity.Product;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.PickupPointMapper;
import com.campus.groupbuy.mapper.ProductMapper;
import com.campus.groupbuy.service.impl.ActivityServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("团购活动服务")
class ActivityServiceImplTest {

    @Mock private GroupActivityMapper activityMapper;
    @Mock private PickupPointMapper pickupPointMapper;
    @Mock private ProductMapper productMapper;
    @Mock private ActivityCacheService activityCacheService;
    @InjectMocks private ActivityServiceImpl activityService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(2L, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private ActivityCreateRequest req() {
        ActivityCreateRequest r = new ActivityCreateRequest();
        r.setProductId(1L);
        r.setGroupPrice(new BigDecimal("9.90"));
        r.setTargetCount(5);
        r.setLimitPerUser(2);
        r.setStock(100);
        r.setStartTime(LocalDateTime.now().minusHours(1));
        r.setEndTime(LocalDateTime.now().plusHours(3));
        return r;
    }

    @Test
    @DisplayName("限时规则：单场超过 24 小时被拒")
    void createOverLimitHours() {
        PickupPoint p = new PickupPoint();
        p.setId(1L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(p);
        when(productMapper.selectById(1L)).thenReturn(new Product());
        ActivityCreateRequest r = req();
        r.setEndTime(LocalDateTime.now().plusDays(3));
        BizException e = assertThrows(BizException.class, () -> activityService.create(r));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
    }

    @Test
    @DisplayName("未绑定自提点的团长不能开团")
    void leaderWithoutPoint() {
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(null);
        BizException e = assertThrows(BizException.class, () -> activityService.create(req()));
        assertEquals(ResultCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("商品不存在")
    void productNotFound() {
        PickupPoint p = new PickupPoint();
        p.setId(1L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(p);
        when(productMapper.selectById(1L)).thenReturn(null);
        BizException e = assertThrows(BizException.class, () -> activityService.create(req()));
        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getCode());
    }

    @Test
    @DisplayName("结束时间早于开始时间被拒")
    void badTimeRange() {
        PickupPoint p = new PickupPoint();
        p.setId(1L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(p);
        when(productMapper.selectById(1L)).thenReturn(new Product());
        ActivityCreateRequest r = req();
        r.setEndTime(r.getStartTime().minusHours(1));
        BizException e = assertThrows(BizException.class, () -> activityService.create(r));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
    }

    @Test
    @DisplayName("开团成功落库为待开始状态")
    void createSuccess() {
        PickupPoint p = new PickupPoint();
        p.setId(1L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(p);
        when(productMapper.selectById(1L)).thenReturn(new Product());
        when(activityMapper.insert(any(GroupActivity.class))).thenAnswer(inv -> {
            GroupActivity a = inv.getArgument(0);
            a.setId(77L);
            assertEquals(0, a.getStatus());
            return 1;
        });
        assertEquals(77L, activityService.create(req()));
    }

    @Test
    @DisplayName("非本点活动不能改状态")
    void changeStatusForbidden() {
        GroupActivity a = new GroupActivity();
        a.setId(1L);
        a.setStatus(0);
        a.setPickupPointId(9L);
        when(activityMapper.selectById(1L)).thenReturn(a);
        PickupPoint p = new PickupPoint();
        p.setId(1L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(p);
        BizException e = assertThrows(BizException.class, () -> activityService.changeStatus(1L, 3));
        assertEquals(ResultCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("状态机非法跃迁被拒")
    void changeStatusIllegal() {
        GroupActivity a = new GroupActivity();
        a.setId(1L);
        a.setStatus(3);
        a.setPickupPointId(1L);
        when(activityMapper.selectById(1L)).thenReturn(a);
        PickupPoint p = new PickupPoint();
        p.setId(1L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(p);
        BizException e = assertThrows(BizException.class, () -> activityService.changeStatus(1L, 1));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), e.getCode());
    }

    @Test
    @DisplayName("合法改状态并清缓存")
    void changeStatusSuccess() {
        GroupActivity a = new GroupActivity();
        a.setId(1L);
        a.setStatus(0);
        a.setPickupPointId(1L);
        when(activityMapper.selectById(1L)).thenReturn(a);
        PickupPoint p = new PickupPoint();
        p.setId(1L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(p);
        when(activityMapper.casStatus(1L, 0, 3)).thenReturn(1);
        activityService.changeStatus(1L, 3);
        verify(activityCacheService).evict(1L);
    }
}
