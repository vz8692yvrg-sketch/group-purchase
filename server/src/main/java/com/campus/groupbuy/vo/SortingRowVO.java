package com.campus.groupbuy.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分拣单明细行：一位居民的提货记录
 */
@Data
public class SortingRowVO {

    private Long orderId;
    private String verifyCode;
    private String userName;
    private String phone;
    private Integer quantity;
    /** 2 待提货 3 已核销 */
    private Integer status;
    private LocalDateTime payTime;

    /** 与订单列表一致的展示号：GP + 8 位主键 */
    public String getOrderNo() {
        return orderId == null ? null : String.format("GP%08d", orderId);
    }
}
