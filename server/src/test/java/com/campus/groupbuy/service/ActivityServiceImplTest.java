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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("团购活动服务")
class ActivityServiceImplTest {

    @Mock private GroupActivityMapper activityMapper;
    @Mock private PickupPointMapper pickupPointMapper;
    @Mock private ProductMapper productMapper;
    @Mock private ActivityCacheService activityCacheService;
    @Mock private ObjectProvider<SettleService> settleServiceProvider;
    @Mock private SettleService settleService;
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

    private PickupPoint boundPoint() {
        PickupPoint p = new PickupPoint();
        p.setId(1L);
        p.setStatus(1);
        return p;
    }

    @Test
    @DisplayName("限时规则：单场超过 24 小时被拒")
    void createOverLimitHours() {
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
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
    @DisplayName("自提点被管理员停用后不能开团")
    void disabledPointCannotCreate() {
        PickupPoint p = boundPoint();
        p.setStatus(0);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(p);
        BizException e = assertThrows(BizException.class, () -> activityService.create(req()));
        assertEquals(ResultCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("商品不存在")
    void productNotFound() {
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
        when(productMapper.selectById(1L)).thenReturn(null);
        BizException e = assertThrows(BizException.class, () -> activityService.create(req()));
        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getCode());
    }

    @Test
    @DisplayName("价格边界：团购价不低于管理员定的原价被拒")
    void groupPriceMustBelowOriginPrice() {
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
        Product product = new Product();
        product.setOriginPrice(new BigDecimal("9.90"));
        when(productMapper.selectById(1L)).thenReturn(product);
        BizException e = assertThrows(BizException.class, () -> activityService.create(req()));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
    }

    @Test
    @DisplayName("结束时间早于开始时间被拒")
    void badTimeRange() {
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
        when(productMapper.selectById(1L)).thenReturn(new Product());
        ActivityCreateRequest r = req();
        r.setEndTime(r.getStartTime().minusHours(1));
        BizException e = assertThrows(BizException.class, () -> activityService.create(r));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
    }

    @Test
    @DisplayName("开团时间已到：落库即为进行中，居民马上能参团")
    void createStartsImmediately() {
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
        Product product = new Product();
        product.setOriginPrice(new BigDecimal("19.90"));
        when(productMapper.selectById(1L)).thenReturn(product);
        when(activityMapper.insert(any(GroupActivity.class))).thenAnswer(inv -> {
            GroupActivity a = inv.getArgument(0);
            a.setId(77L);
            assertEquals(1, a.getStatus());
            return 1;
        });
        assertEquals(77L, activityService.create(req()));
    }

    @Test
    @DisplayName("预约未来开团：落库为待开始，到点由扫描器转进行中")
    void createScheduledStaysPending() {
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
        Product product = new Product();
        product.setOriginPrice(new BigDecimal("19.90"));
        when(productMapper.selectById(1L)).thenReturn(product);
        when(activityMapper.insert(any(GroupActivity.class))).thenAnswer(inv -> {
            GroupActivity a = inv.getArgument(0);
            a.setId(78L);
            assertEquals(0, a.getStatus());
            return 1;
        });
        ActivityCreateRequest r = req();
        r.setStartTime(LocalDateTime.now().plusHours(1));
        r.setEndTime(LocalDateTime.now().plusHours(3));
        assertEquals(78L, activityService.create(r));
    }

    @Test
    @DisplayName("非本点活动不能改状态")
    void changeStatusForbidden() {
        GroupActivity a = new GroupActivity();
        a.setId(1L);
        a.setStatus(0);
        a.setPickupPointId(9L);
        when(activityMapper.selectById(1L)).thenReturn(a);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
        BizException e = assertThrows(BizException.class, () -> activityService.changeStatus(1L, 3));
        assertEquals(ResultCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("管理员可以监管非本点活动（不受自提点归属限制）")
    void adminCanChangeAnyActivity() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(1L, null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        GroupActivity a = new GroupActivity();
        a.setId(1L);
        a.setStatus(0);
        a.setPickupPointId(9L);
        when(activityMapper.selectById(1L)).thenReturn(a);
        when(activityMapper.casStatus(1L, 0, 3)).thenReturn(1);
        activityService.changeStatus(1L, 3);
        verify(activityCacheService).evict(1L);
    }

    @Test
    @DisplayName("已结束不允许手动设置（必须倒计时到点自动收团）")
    void manualSuccessRejected() {
        GroupActivity a = new GroupActivity();
        a.setId(1L);
        a.setStatus(1);
        a.setPickupPointId(1L);
        when(activityMapper.selectById(1L)).thenReturn(a);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
        BizException e = assertThrows(BizException.class, () -> activityService.changeStatus(1L, 2));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), e.getCode());
    }

    @Test
    @DisplayName("提前终止进行中的活动会触发逐单退款")
    void earlyEndTriggersRefund() {
        GroupActivity a = new GroupActivity();
        a.setId(1L);
        a.setStatus(1);
        a.setPickupPointId(1L);
        when(activityMapper.selectById(1L)).thenReturn(a);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
        when(settleServiceProvider.getObject()).thenReturn(settleService);
        when(settleService.failAndRefund(eq(1L), anyString())).thenReturn(true);
        activityService.changeStatus(1L, 3);
        verify(settleService).failAndRefund(eq(1L), anyString());
    }

    @Test
    @DisplayName("状态机非法跃迁被拒")
    void changeStatusIllegal() {
        GroupActivity a = new GroupActivity();
        a.setId(1L);
        a.setStatus(3);
        a.setPickupPointId(1L);
        when(activityMapper.selectById(1L)).thenReturn(a);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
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
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(boundPoint());
        when(activityMapper.casStatus(1L, 0, 3)).thenReturn(1);
        activityService.changeStatus(1L, 3);
        verify(activityCacheService).evict(1L);
    }
}