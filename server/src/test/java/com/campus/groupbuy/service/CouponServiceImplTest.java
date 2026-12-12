package com.campus.groupbuy.service;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.CouponForm;
import com.campus.groupbuy.entity.Coupon;
import com.campus.groupbuy.entity.UserCoupon;
import com.campus.groupbuy.mapper.CouponMapper;
import com.campus.groupbuy.mapper.UserCouponMapper;
import com.campus.groupbuy.service.impl.CouponServiceImpl;
import com.campus.groupbuy.vo.UserCouponVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 优惠券业务单元测试：不启动 Spring，Mapper 全部 mock。
 * 重点是几条硬规则——领完即止、一人一张、券必须属于本人、未达门槛不能抵扣、抵扣不超过订单金额。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("优惠券业务规则")
class CouponServiceImplTest {

    private static final long USER_ID = 7L;

    @Mock private CouponMapper couponMapper;
    @Mock private UserCouponMapper userCouponMapper;
    @InjectMocks private CouponServiceImpl couponService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_ID, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /** 构造一张可领取的券 */
    private Coupon availableCoupon() {
        Coupon coupon = new Coupon();
        coupon.setId(11L);
        coupon.setName("满50减8元券");
        coupon.setThreshold(new BigDecimal("50"));
        coupon.setAmount(new BigDecimal("8"));
        coupon.setTotal(200);
        coupon.setStatus(1);
        coupon.setStartTime(LocalDateTime.now().minusDays(1));
        coupon.setEndTime(LocalDateTime.now().plusDays(30));
        return coupon;
    }

    private UserCoupon userCoupon(int status, long ownerId) {
        UserCoupon uc = new UserCoupon();
        uc.setId(101L);
        uc.setCouponId(11L);
        uc.setUserId(ownerId);
        uc.setStatus(status);
        return uc;
    }

    private CouponForm form(String name, BigDecimal amount, int total) {
        CouponForm f = new CouponForm();
        f.setName(name);
        f.setAmount(amount);
        f.setTotal(total);
        f.setThreshold(BigDecimal.ZERO);
        f.setStartTime(LocalDateTime.now().minusHours(1));
        f.setEndTime(LocalDateTime.now().plusDays(7));
        return f;
    }

    // ---------------- 领券 ----------------

    @Test
    @DisplayName("领取成功：先扣总量再写领取记录")
    void receiveOk() {
        when(couponMapper.selectById(11L)).thenReturn(availableCoupon());
        when(couponMapper.claim(11L)).thenReturn(1);
        when(userCouponMapper.insert(any(UserCoupon.class))).thenReturn(1);

        couponService.receive(11L);

        verify(couponMapper).claim(11L);
        verify(userCouponMapper).insert(any(UserCoupon.class));
    }

    @Test
    @DisplayName("券不存在 → 40401")
    void receiveNotFound() {
        when(couponMapper.selectById(11L)).thenReturn(null);
        BizException ex = assertThrows(BizException.class, () -> couponService.receive(11L));
        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getCode());
        verify(couponMapper, never()).claim(anyLong());
    }

    @Test
    @DisplayName("券已下架 → 40901，且不再扣总量")
    void receiveOffline() {
        Coupon coupon = availableCoupon();
        coupon.setStatus(0);
        when(couponMapper.selectById(11L)).thenReturn(coupon);

        BizException ex = assertThrows(BizException.class, () -> couponService.receive(11L));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), ex.getCode());
        verify(couponMapper, never()).claim(anyLong());
    }

    @Test
    @DisplayName("券已过有效期 → 40901")
    void receiveExpired() {
        Coupon coupon = availableCoupon();
        coupon.setEndTime(LocalDateTime.now().minusMinutes(1));
        when(couponMapper.selectById(11L)).thenReturn(coupon);

        BizException ex = assertThrows(BizException.class, () -> couponService.receive(11L));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("总量已领完（CAS 影响 0 行）→ 40901 来晚了")
    void receiveSoldOut() {
        when(couponMapper.selectById(11L)).thenReturn(availableCoupon());
        when(couponMapper.claim(11L)).thenReturn(0);

        BizException ex = assertThrows(BizException.class, () -> couponService.receive(11L));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), ex.getCode());
        verify(userCouponMapper, never()).insert(any(UserCoupon.class));
    }

    @Test
    @DisplayName("同一张券领第二次（唯一索引冲突）→ 40902")
    void receiveDuplicate() {
        when(couponMapper.selectById(11L)).thenReturn(availableCoupon());
        when(couponMapper.claim(11L)).thenReturn(1);
        when(userCouponMapper.insert(any(UserCoupon.class))).thenThrow(new DuplicateKeyException("uk_coupon_user"));

        BizException ex = assertThrows(BizException.class, () -> couponService.receive(11L));
        assertEquals(ResultCode.DUPLICATE.getCode(), ex.getCode());
    }

    // ---------------- 抵扣计算 ----------------

    @Test
    @DisplayName("用别人的券 → 40301")
    void calcDiscountNotMine() {
        when(userCouponMapper.selectById(101L)).thenReturn(userCoupon(0, 999L));
        BizException ex = assertThrows(BizException.class,
                () -> couponService.calcDiscount(USER_ID, 101L, new BigDecimal("60")));
        assertEquals(ResultCode.FORBIDDEN.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("券已使用 → 40901")
    void calcDiscountUsed() {
        when(userCouponMapper.selectById(101L)).thenReturn(userCoupon(1, USER_ID));
        BizException ex = assertThrows(BizException.class,
                () -> couponService.calcDiscount(USER_ID, 101L, new BigDecimal("60")));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("券已下架 → 40901")
    void calcDiscountOffline() {
        when(userCouponMapper.selectById(101L)).thenReturn(userCoupon(0, USER_ID));
        Coupon coupon = availableCoupon();
        coupon.setStatus(0);
        when(couponMapper.selectById(11L)).thenReturn(coupon);

        BizException ex = assertThrows(BizException.class,
                () -> couponService.calcDiscount(USER_ID, 101L, new BigDecimal("60")));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("订单未达门槛 → 40001，并提示门槛金额")
    void calcDiscountBelowThreshold() {
        when(userCouponMapper.selectById(101L)).thenReturn(userCoupon(0, USER_ID));
        when(couponMapper.selectById(11L)).thenReturn(availableCoupon());

        BizException ex = assertThrows(BizException.class,
                () -> couponService.calcDiscount(USER_ID, 101L, new BigDecimal("30")));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
        assertEquals(true, ex.getMessage().contains("50"));
    }

    @Test
    @DisplayName("正常满 50 减 8 → 抵扣 8 元")
    void calcDiscountOk() {
        when(userCouponMapper.selectById(101L)).thenReturn(userCoupon(0, USER_ID));
        when(couponMapper.selectById(11L)).thenReturn(availableCoupon());

        assertEquals(new BigDecimal("8"), couponService.calcDiscount(USER_ID, 101L, new BigDecimal("60")));
    }

    @Test
    @DisplayName("订单金额小于券面额时，抵扣不超过订单金额")
    void calcDiscountCappedByAmount() {
        when(userCouponMapper.selectById(101L)).thenReturn(userCoupon(0, USER_ID));
        Coupon coupon = availableCoupon();
        coupon.setThreshold(new BigDecimal("0"));
        when(couponMapper.selectById(11L)).thenReturn(coupon);

        assertEquals(new BigDecimal("5"), couponService.calcDiscount(USER_ID, 101L, new BigDecimal("5")));
    }

    @Test
    @DisplayName("核销用券时被并发抢先（CAS 0 行）→ 40902")
    void markUsedConflict() {
        when(userCouponMapper.markUsed(101L, USER_ID, 500L)).thenReturn(0);
        BizException ex = assertThrows(BizException.class,
                () -> couponService.markUsed(USER_ID, 101L, 500L));
        assertEquals(ResultCode.DUPLICATE.getCode(), ex.getCode());
    }

    // ---------------- 选券 ----------------

    @Test
    @DisplayName("没有可用券 → 返回 null")
    void bestForAmountEmpty() {
        when(userCouponMapper.listUsable(USER_ID, new BigDecimal("100"))).thenReturn(List.of());
        assertNull(couponService.bestForAmount(USER_ID, new BigDecimal("100")));
    }

    @Test
    @DisplayName("有可用券 → 取面额最大的第一张")
    void bestForAmountPicksFirst() {
        UserCouponVO best = new UserCouponVO();
        best.setId(101L);
        when(userCouponMapper.listUsable(USER_ID, new BigDecimal("100"))).thenReturn(List.of(best));
        assertEquals(101L, couponService.bestForAmount(USER_ID, new BigDecimal("100")));
    }

    // ---------------- 后台管理 ----------------

    @Test
    @DisplayName("发行券名称为空 → 40001")
    void createRejectsBlankName() {
        BizException ex = assertThrows(BizException.class,
                () -> couponService.create(form("  ", new BigDecimal("5"), 100)));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("面额为 0 → 40001")
    void createRejectsZeroAmount() {
        BizException ex = assertThrows(BizException.class,
                () -> couponService.create(form("满10减0", BigDecimal.ZERO, 100)));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("结束时间早于开始时间 → 40001")
    void createRejectsBadTimeRange() {
        CouponForm f = form("满10减5", new BigDecimal("5"), 100);
        f.setEndTime(f.getStartTime().minusHours(1));
        BizException ex = assertThrows(BizException.class, () -> couponService.create(f));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("修改总量小于已领取数量 → 40001")
    void updateRejectsTotalLessThanReceived() {
        Coupon exists = availableCoupon();
        exists.setReceived(120);
        when(couponMapper.selectById(11L)).thenReturn(exists);

        BizException ex = assertThrows(BizException.class,
                () -> couponService.update(11L, form("满50减8元券", new BigDecimal("8"), 100)));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("删除不存在的券 → 40401")
    void deleteMissing() {
        when(couponMapper.deleteById(11L)).thenReturn(0);
        BizException ex = assertThrows(BizException.class, () -> couponService.delete(11L));
        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getCode());
    }
}
