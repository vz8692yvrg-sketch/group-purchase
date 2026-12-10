package com.campus.groupbuy.entity;

import java.time.LocalDateTime;
import lombok.Data;

/**
 * 用户领取的优惠券：0 未使用 / 1 已使用 / 2 已过期
 */
@Data
public class UserCoupon {

    private Long id;
    private Long couponId;
    private Long userId;
    private Integer status;
    private Long orderId;
    private LocalDateTime receivedAt;
    private LocalDateTime usedAt;
}
