package com.campus.groupbuy.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class UserCouponVO {

    private Long id;
    private Long couponId;
    private String name;
    private BigDecimal threshold;
    private BigDecimal amount;
    /** 0 未使用 1 已使用 2 已过期 */
    private Integer status;
    private Long orderId;
    private LocalDateTime receivedAt;
    private LocalDateTime usedAt;
    private LocalDateTime endTime;
    /** 未使用但已过截止时间 */
    private Boolean expired;
}
