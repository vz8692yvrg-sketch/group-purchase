package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;


/**
 * 团购订单表
 */
@Data
public class GroupOrder {

    private Long id;
    private Long activityId;
    private Long userId;
    private Integer quantity;
    private BigDecimal amount;
    /** 优惠券抵扣金额 */
    private BigDecimal discountAmount;
    /** 使用的用户券 ID */
    private Long userCouponId;
    private Long activeFlag;
    private Integer status;
    private String verifyCode;
    private LocalDateTime payTime;
    private LocalDateTime verifyTime;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

