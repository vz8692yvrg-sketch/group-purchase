package com.campus.groupbuy.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class OrderVO {

    private Long id;
    private Long activityId;
    private String productName;
    private String pickupPointName;
    /** 下单居民姓名（团长 / 管理员订单列表使用，居民自己看时也返回本人姓名） */
    private String userName;
    /** 负责该订单自提点的团长姓名 */
    private String leaderName;
    private Integer quantity;
    private BigDecimal amount;
    /** 优惠券抵扣金额，0 表示未用券 */
    private BigDecimal discountAmount;
    private Integer status;
    /** 售后申请状态：null 未申请 / 0 待审核 / 1 已通过 / 2 已驳回 */
    private Integer refundStatus;
    private String verifyCode;
    private LocalDateTime payTime;
    private LocalDateTime verifyTime;
    private LocalDateTime createdAt;

    /** 对外展示的订单号：GP + 8 位主键，前端不再自行拼接 */
    public String getOrderNo() {
        return id == null ? null : String.format("GP%08d", id);
    }
}

