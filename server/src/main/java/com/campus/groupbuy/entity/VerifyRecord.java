package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;


/**
 * 核销记录表
 */
@Data
public class VerifyRecord {

    private Long id;
    private Long orderId;
    private Long leaderUserId;
    private LocalDateTime verifyTime;
    private String clientIp;
}
