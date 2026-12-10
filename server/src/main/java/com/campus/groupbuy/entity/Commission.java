package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 团长佣金：成团时生成（待结算），核销后结算，退款作废
 */
@Data
public class Commission {

    private Long id;
    private Long orderId;
    private Long activityId;
    private Long leaderUserId;
    private BigDecimal orderAmount;
    private BigDecimal rate;
    private BigDecimal amount;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime settledAt;
}
