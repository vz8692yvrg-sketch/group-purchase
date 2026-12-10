package com.campus.groupbuy.service;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.dto.CouponForm;
import com.campus.groupbuy.vo.CouponVO;
import com.campus.groupbuy.vo.UserCouponVO;

import java.math.BigDecimal;
import java.util.List;

public interface CouponService {

    /** 居民端：当前可领的券（带“已领”标记） */
    List<CouponVO> listAvailable();

    /** 领券：总量 CAS 扣减 + 用户唯一索引，双重防超发/重复领 */
    void receive(Long couponId);

    /** 我的券 */
    List<UserCouponVO> myCoupons(Integer status);

    /** 下单页可选券：按订单金额筛出可用券 */
    List<UserCouponVO> usable(BigDecimal amount);

    /** 校验券并返回可抵扣金额（下单第一步） */
    BigDecimal calcDiscount(Long userId, Long userCouponId, BigDecimal amount);

    /** 订单落库后把券置为已使用（下单第二步） */
    void markUsed(Long userId, Long userCouponId, Long orderId);

    PageResult<CouponVO> pageAdmin(String keyword, Integer status, int pageNum, int pageSize);

    Long create(CouponForm form);

    void update(Long id, CouponForm form);

    void changeStatus(Long id, Integer status);

    void delete(Long id);
}
