package com.campus.groupbuy.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class CouponForm {

    private String name;
    private BigDecimal threshold;
    private BigDecimal amount;
    private Integer total;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
}
