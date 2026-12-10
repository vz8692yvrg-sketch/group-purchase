package com.campus.groupbuy.service;

import com.campus.groupbuy.dto.PaymentCallbackRequest;

import java.math.BigDecimal;

public interface PaymentService {

    /** 模拟支付回调：验签 + 幂等 + 状态机 + 触发成团判定 */
    void callback(PaymentCallbackRequest request);

    /** 当前登录用户为自己的订单生成回调签名（校验归属与金额） */
    String signForCurrentUser(Long orderId, String outTradeNo, BigDecimal amount);

    /** 原始签名算法，供回调内部与测试使用 */
    String sign(Long orderId, String outTradeNo, String amount);
}
