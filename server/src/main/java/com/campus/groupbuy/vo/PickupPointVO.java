package com.campus.groupbuy.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 自提点视图：团长看自己的点，管理员看全平台
 */
@Data
public class PickupPointVO {

    private Long id;
    private String name;
    private String address;
    private Long leaderUserId;
    private String leaderName;
    private String leaderUsername;
    private String leaderPhone;
    /** 1 营业 / 0 停用 */
    private Integer status;
    /** 佣金比例（0~0.5），仅管理员可修改 */
    private BigDecimal commissionRate;
}