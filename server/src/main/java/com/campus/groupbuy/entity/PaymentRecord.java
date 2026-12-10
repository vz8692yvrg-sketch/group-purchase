package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;


/**
 * 支付流水表
 */
@Data
public class PaymentRecord {

    private Long id;
    private Long orderId;
    private String outTradeNo;
    private BigDecimal amount;
    private Integer payStatus;
    private LocalDateTime callbackTime;
    private LocalDateTime createdAt;
}
