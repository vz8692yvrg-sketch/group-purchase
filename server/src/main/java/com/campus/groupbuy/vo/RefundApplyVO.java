package com.campus.groupbuy.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class RefundApplyVO {

    private Long id;
    private Long orderId;
    private Long userId;
    private Long activityId;
    private BigDecimal amount;
    private String reason;
    /** 0 待审核 1 已通过 2 已驳回 */
    private Integer status;
    private Long auditBy;
    private LocalDateTime auditTime;
    private String auditRemark;
    private LocalDateTime createdAt;
    private String verifyCode;
    private Integer orderStatus;
    private String productName;
    private String userName;
    private String pickupPointName;
}
