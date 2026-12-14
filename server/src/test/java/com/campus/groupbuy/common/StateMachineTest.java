package com.campus.groupbuy.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("状态机转移表")
class StateMachineTest {

    @Test
    @DisplayName("活动 待开始 -> 进行中 合法")
    void activityStartOk() {
        assertDoesNotThrow(() -> StateMachine.assertActivity(0, 1));
    }

    @Test
    @DisplayName("活动 进行中 -> 待开始 非法")
    void activityBackIllegal() {
        BizException e = assertThrows(BizException.class, () -> StateMachine.assertActivity(1, 0));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), e.getCode());
    }

    @Test
    @DisplayName("订单 待支付 -> 已支付 合法")
    void orderPayOk() {
        assertDoesNotThrow(() -> StateMachine.assertOrder(0, 1));
    }

    @Test
    @DisplayName("订单 已支付 -> 拼团失败 -> 已退款 合法")
    void orderFailFlow() {
        assertDoesNotThrow(() -> StateMachine.assertOrder(1, 6));
        assertDoesNotThrow(() -> StateMachine.assertOrder(6, 5));
    }

    @Test
    @DisplayName("订单 拼团失败 -> 待提货 非法（未成团不能提货）")
    void orderFailToPickupIllegal() {
        assertThrows(BizException.class, () -> StateMachine.assertOrder(6, 2));
    }

    @Test
    @DisplayName("订单 已核销 -> 已取消 非法")
    void orderVerifiedToCancelIllegal() {
        assertThrows(BizException.class, () -> StateMachine.assertOrder(3, 4));
    }

    @Test
    @DisplayName("订单 自身到自身 非法（防重复提交）")
    void orderSelfIllegal() {
        assertThrows(BizException.class, () -> StateMachine.assertOrder(2, 2));
    }
}
