package com.campus.groupbuy.vo;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StatsOverviewVO {

    private Integer activityTotal;
    private Integer successCount;
    private Integer failCount;
    private Integer paidOrders;
    private BigDecimal gmv;
    private BigDecimal refundAmount;
}
