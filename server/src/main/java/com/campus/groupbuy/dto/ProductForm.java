package com.campus.groupbuy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 后台新增 / 编辑商品的入参
 */
@Data
public class ProductForm {

    @NotBlank(message = "商品名称不能为空")
    @Size(max = 64, message = "商品名称最多 64 个字")
    private String name;

    private String coverImg;

    @NotNull(message = "原价不能为空")
    @DecimalMin(value = "0.01", message = "原价必须大于 0")
    private BigDecimal originPrice;

    @NotBlank(message = "分类不能为空")
    @Size(max = 32, message = "分类名最多 32 个字")
    private String category;

    @Size(max = 255, message = "商品描述最多 255 个字")
    private String description;

    @Size(max = 8, message = "单位最多 8 个字")
    private String unit;

    /** 1 上架 0 下架，默认上架 */
    private Integer status;
}
