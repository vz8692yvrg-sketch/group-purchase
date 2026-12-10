package com.campus.groupbuy.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 商品分类及其在售数量
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CategoryVO {

    private String name;
    private Integer count;
}
