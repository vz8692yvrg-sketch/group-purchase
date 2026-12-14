package com.campus.groupbuy.service;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.CreateOrderRequest;
import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.entity.GroupOrder;
import com.campus.groupbuy.entity.Product;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.mapper.PickupPointMapper;
import com.campus.groupbuy.mapper.ProductMapper;
import com.campus.groupbuy.mapper.StockLogMapper;
import com.campus.groupbuy.service.impl.OrderServiceImpl;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("参团下单核心逻辑")
class OrderServiceImplTest {

    @Mock private GroupActivityMapper activityMapper;
    @Mock private GroupOrderMapper orderMapper;
    @Mock private PickupPointMapper pickupPointMapper;
    @Mock private ProductMapper productMapper;
    @Mock private StockLogMapper stockLogMapper;
    @Mock private StockService stockService;
    @Mock private RateLimitService rateLimitService;
    @Mock private ActivityCacheService activityCacheService;
    @Mock private CouponService couponService;

    @InjectMocks private OrderServiceImpl orderService;

    private CreateOrderRequest request;
    private GroupActivity activity;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(4L, null, List.of()));

        request = new CreateOrderRequest();
        request.setActivityId(1L);
        request.setQuantity(1);

        activity = new GroupActivity();
        activity.setId(1L);
        activity.setProductId(9L);
        activity.setStatus(1);
        activity.setStock(100);
        activity.setSold(0);
        activity.setLimitPerUser(2);
        activity.setGroupPrice(new BigDecimal("9.90"));
        activity.setStartTime(LocalDateTime.now().minusDays(1));
        activity.setEndTime(LocalDateTime.now().plusDays(1));

        Product product = new Product();
        product.setId(9L);
        product.setStatus(1);
        lenient().when(productMapper.selectById(anyLong())).thenReturn(product);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("超限流被拒绝")
    void rateLimited() {
        when(rateLimitService.tryAcquire(4L)).thenReturn(false);
        BizException e = assertThrows(BizException.class, () -> orderService.create(request));
        assertEquals(ResultCode.TOO_MANY_REQUESTS.getCode(), e.getCode());
        verify(activityMapper, never()).selectById(anyLong());
    }

    @Test
    @DisplayName("活动不存在")
    void activityNotFound() {
        when(rateLimitService.tryAcquire(4L)).thenReturn(true);
        when(activityMapper.selectById(1L)).thenReturn(null);
        BizException e = assertThrows(BizException.class, () -> orderService.create(request));
        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getCode());
    }

    @Test
    @DisplayName("活动未开团不允许下单")
    void activityNotOnSale() {
        when(rateLimitService.tryAcquire(4L)).thenReturn(true);
        activity.setStatus(0);
        activity.setStartTime(LocalDateTime.now().plusDays(1));
        when(activityMapper.selectById(1L)).thenReturn(activity);
        BizException e = assertThrows(BizException.class, () -> orderService.create(request));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), e.getCode());
    }

    @Test
    @DisplayName("超过每人限购")
    void exceedLimitPerUser() {
        when(rateLimitService.tryAcquire(4L)).thenReturn(true);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        request.setQuantity(5);
        BizException e = assertThrows(BizException.class, () -> orderService.create(request));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
    }

    @Test
    @DisplayName("Redis 库存不足直接返回，不触达数据库")
    void stockNotEnough() {
        when(rateLimitService.tryAcquire(4L)).thenReturn(true);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(stockService.tryDeduct(1L, 1)).thenReturn(0L);
        BizException e = assertThrows(BizException.class, () -> orderService.create(request));
        assertEquals(ResultCode.DUPLICATE.getCode(), e.getCode());
        verify(activityMapper, never()).deductStock(anyLong(), anyInt());
    }

    @Test
    @DisplayName("同一人重复参团回滚库存")
    void duplicateBuyer() {
        when(rateLimitService.tryAcquire(4L)).thenReturn(true);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(stockService.tryDeduct(1L, 1)).thenReturn(1L);
        when(stockService.markBuyer(1L, 4L)).thenReturn(false);
        BizException e = assertThrows(BizException.class, () -> orderService.create(request));
        assertEquals(ResultCode.DUPLICATE.getCode(), e.getCode());
        verify(stockService).rollback(1L, 1);
    }

    @Test
    @DisplayName("正常下单：订单落库并记录库存流水")
    void createSuccess() {
        when(rateLimitService.tryAcquire(4L)).thenReturn(true);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(stockService.tryDeduct(1L, 1)).thenReturn(1L);
        when(stockService.markBuyer(1L, 4L)).thenReturn(true);
        when(activityMapper.deductStock(1L, 1)).thenReturn(1);
        // 没有可用券：自动择优返回空，按原价成交
        when(couponService.bestForAmount(anyLong(), any(BigDecimal.class))).thenReturn(null);
        when(orderMapper.insert(any(GroupOrder.class))).thenAnswer(inv -> {
            GroupOrder o = inv.getArgument(0);
            o.setId(999L);
            return 1;
        });

        Long id = orderService.create(request);
        assertEquals(999L, id);
        verify(orderMapper).insert(any(GroupOrder.class));
        verify(stockLogMapper).insert(any());
        verify(activityCacheService).evict(1L);
    }

    @Test
    @DisplayName("拼团中的订单不下发核销码：没成团不能去自提点")
    void detailHidesVerifyCodeWhileGrouping() {
        com.campus.groupbuy.vo.OrderVO vo = new com.campus.groupbuy.vo.OrderVO();
        vo.setId(500L);
        vo.setStatus(1);
        vo.setVerifyCode("V1234567890");
        when(orderMapper.selectVoById(500L)).thenReturn(vo);
        GroupOrder order = new GroupOrder();
        order.setId(500L);
        order.setUserId(4L);
        when(orderMapper.selectById(500L)).thenReturn(order);

        com.campus.groupbuy.vo.OrderVO result = orderService.detail(500L);

        org.junit.jupiter.api.Assertions.assertNull(result.getVerifyCode());
    }

    @Test
    @DisplayName("已成团（待提货）的订单正常下发核销码")
    void detailKeepsVerifyCodeAfterGroupSuccess() {
        com.campus.groupbuy.vo.OrderVO vo = new com.campus.groupbuy.vo.OrderVO();
        vo.setId(501L);
        vo.setStatus(2);
        vo.setVerifyCode("V9876543210");
        when(orderMapper.selectVoById(501L)).thenReturn(vo);
        GroupOrder order = new GroupOrder();
        order.setId(501L);
        order.setUserId(4L);
        when(orderMapper.selectById(501L)).thenReturn(order);

        com.campus.groupbuy.vo.OrderVO result = orderService.detail(501L);

        assertEquals("V9876543210", result.getVerifyCode());
    }

    @Test
    @DisplayName("未指定券时自动用最优惠券并抵扣")
    void autoPicksBestCoupon() {
        when(rateLimitService.tryAcquire(4L)).thenReturn(true);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(stockService.tryDeduct(1L, 1)).thenReturn(1L);
        when(stockService.markBuyer(1L, 4L)).thenReturn(true);
        when(activityMapper.deductStock(1L, 1)).thenReturn(1);
        when(couponService.bestForAmount(anyLong(), any(BigDecimal.class))).thenReturn(88L);
        when(couponService.calcDiscount(anyLong(), anyLong(), any(BigDecimal.class)))
                .thenReturn(new BigDecimal("2.00"));
        when(orderMapper.insert(any(GroupOrder.class))).thenAnswer(inv -> {
            GroupOrder o = inv.getArgument(0);
            o.setId(999L);
            return 1;
        });

        orderService.create(request);

        org.mockito.ArgumentCaptor<GroupOrder> captor =
                org.mockito.ArgumentCaptor.forClass(GroupOrder.class);
        verify(orderMapper).insert(captor.capture());
        GroupOrder saved = captor.getValue();
        assertEquals(88L, saved.getUserCouponId());
        assertEquals(new BigDecimal("7.90"), saved.getAmount());
        assertEquals(new BigDecimal("2.00"), saved.getDiscountAmount());
        verify(couponService).markUsed(4L, 88L, 999L);
    }
}
