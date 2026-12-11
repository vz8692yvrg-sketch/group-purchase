package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import lombok.Data;


/**
 * 自提点（与团长一对一）
 */
@Data
public class PickupPoint {

    private Long id;
    private String name;
    private String address;
    private Long leaderUserId;
    private Integer status;
    /** 团长佣金比例（0~0.5），仅管理员可修改 */
    private BigDecimal commissionRate;
}
