package com.campus.groupbuy.dto;

import lombok.Data;

@Data
public class RefundApplyRequest {

    private Long orderId;
    private String reason;
}
