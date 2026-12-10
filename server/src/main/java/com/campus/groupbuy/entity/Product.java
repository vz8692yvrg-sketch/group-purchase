package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;


/**
 * 商品表
 */
@Data
public class Product {

    private Long id;
    private String name;
    private String coverImg;
    private BigDecimal originPrice;
    private String category;
    /** 商品描述，后台可编辑 */
    private String description;
    /** 计价单位：斤 / 份 / 袋 / 盒 */
    private String unit;
    private Integer status;
}
