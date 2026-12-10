package com.campus.groupbuy.vo;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class CommissionSummaryVO {

    private BigDecimal pendingAmount;
    private BigDecimal settledAmount;
    private BigDecimal voidAmount;
    private Integer orderCount;
    /** 排行用：团长名与累计佣金 */
    private String leaderName;
    private BigDecimal totalAmount;
}
