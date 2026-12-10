package com.campus.groupbuy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 模拟支付回调报文
 */
@Data
public class PaymentCallbackRequest {

    @NotNull(message = "订单 ID 不能为空")
    private Long orderId;

    @NotBlank(message = "外部交易号不能为空")
    private String outTradeNo;

    @NotNull(message = "金额不能为空")
    @DecimalMin(value = "0.01", message = "金额必须大于 0")
    private BigDecimal amount;

    @NotBlank(message = "签名不能为空")
    private String sign;
}
