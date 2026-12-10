package com.campus.groupbuy.dto;

import com.campus.groupbuy.common.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 后台商品分页查询：与面向居民的在售列表不同，这里能查到下架商品
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProductQuery extends PageQuery {

    private String category;
    private String keyword;
    /** 1 上架 0 下架，null 表示全部 */
    private Integer status;
}
