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
    /** 团长上传的活动封面，为空时前端回落到商品封面 */
    private String coverImg;
    private Long pickupPointId;
    private BigDecimal groupPrice;
    private Integer targetCount;
    private Integer limitPerUser;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer stock;
    private Integer sold;
    private Integer status;
    /** 1 已成团：已付款人数达到 targetCount，该团订单可提货 */
    private Integer grouped;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
