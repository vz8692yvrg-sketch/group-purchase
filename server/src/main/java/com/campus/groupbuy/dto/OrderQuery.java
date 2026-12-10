package com.campus.groupbuy.dto;

import com.campus.groupbuy.common.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class OrderQuery extends PageQuery {

    private Integer status;
    /** 按活动筛选（团长 / 管理员订单列表使用） */
    private Long activityId;
    /** 按商品名模糊搜索（管理员订单列表使用） */
    private String keyword;
}
