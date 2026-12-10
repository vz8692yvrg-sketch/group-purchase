package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 售后退款申请：0 待审核 / 1 已通过 / 2 已驳回
 */
@Data
public class RefundApply {

    private Long id;
    private Long orderId;
    private Long userId;
    private Long activityId;
    private BigDecimal amount;
    private String reason;
    private Integer status;
    private Long auditBy;
    private LocalDateTime auditTime;
    private String auditRemark;
    private LocalDateTime createdAt;
}
