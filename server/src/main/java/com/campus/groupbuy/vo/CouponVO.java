package com.campus.groupbuy.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class CouponVO {

    private Long id;
    private String name;
    private BigDecimal threshold;
    private BigDecimal amount;
    private Integer total;
    private Integer received;
    private Integer remain;
    /** 当前用户是否已领 */
    private Boolean receivedFlag;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    private LocalDateTime createdAt;
}
