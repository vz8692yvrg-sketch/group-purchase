package com.campus.groupbuy.dto;

import com.campus.groupbuy.common.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 活动组合查询条件：状态 + 关键词 + 价格区间 + 排序，全部走动态 SQL
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ActivityQuery extends PageQuery {

    private Integer status;
    private String keyword;
    /** 商品分类，对应 product.category */
    private String category;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    /** priceAsc / priceDesc / hot / latest */
    private String orderBy;
    /** 按团长筛选（自提点绑定的团长用户 ID） */
    private Long leaderId;
    /** 按自提点筛选：只查该自提点开的团 */
    private Long pickupPointId;
    /** scope=mine 时只查当前登录团长自己发起的活动，由 Service 填充 leaderId */
    private String scope;
}
