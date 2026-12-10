package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;


/**
 * 团购活动表（核心）
 */
@Data
public class GroupActivity {

    private Long id;
    private Long productId;
    private Long pickupPointId;
    private BigDecimal groupPrice;
    private Integer targetCount;
    private Integer limitPerUser;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer stock;
    private Integer sold;
    private Integer status;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
