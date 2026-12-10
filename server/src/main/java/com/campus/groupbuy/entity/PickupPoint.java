package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
}
