package com.campus.groupbuy.vo;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class LeaderRankVO {

    private Long pointId;
    private String pointName;
    private String leaderName;
    /** 已成团场次 */
    private Integer activityCount;
    private Integer orderCount;
    private BigDecimal gmv;
    /** 核销率（%）：已提货订单 / 成交订单 */
    private BigDecimal verifyRate;
    private Integer rankNo;
}
