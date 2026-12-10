package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 优惠券模板（平台发行，居民领取后下单抵扣）
 */
@Data
public class Coupon {

    private Long id;
    private String name;
    private BigDecimal threshold;
    private BigDecimal amount;
    private Integer total;
    private Integer received;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    private LocalDateTime createdAt;
}
