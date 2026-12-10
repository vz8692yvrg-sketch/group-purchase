package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;


/**
 * 库存流水表（压测与对账证据）
 */
@Data
public class StockLog {

    private Long id;
    private Long activityId;
    private Long orderId;
    private String source;
    private Integer beforeStock;
    private Integer afterStock;
    private LocalDateTime createdAt;
}
