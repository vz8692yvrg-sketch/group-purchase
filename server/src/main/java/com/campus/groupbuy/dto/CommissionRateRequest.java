package com.campus.groupbuy.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 管理员设置自提点佣金比例（0 ~ 50%）
 */
@Data
public class CommissionRateRequest {

    @NotNull(message = "佣金比例不能为空")
    @DecimalMin(value = "0.00", message = "佣金比例不能小于 0")
    @DecimalMax(value = "0.50", message = "佣金比例最高 50%")
    private BigDecimal rate;
}