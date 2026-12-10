package com.campus.groupbuy.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class CommissionVO {

    private Long id;
    private Long orderId;
    private Long activityId;
    private Long leaderUserId;
    private String leaderName;
    private String productName;
    private String verifyCode;
    private BigDecimal orderAmount;
    private BigDecimal rate;
    private BigDecimal amount;
    /** 0 待结算 1 已结算 2 已作废 */
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime settledAt;
}
