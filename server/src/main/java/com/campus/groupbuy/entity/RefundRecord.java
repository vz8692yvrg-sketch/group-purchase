package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;


/**
 * 退款记录表
 */
@Data
public class RefundRecord {

    private Long id;
    private Long orderId;
    private Long activityId;
    private BigDecimal amount;
    private Integer status;
    private String reason;
    private LocalDateTime createdAt;
}
