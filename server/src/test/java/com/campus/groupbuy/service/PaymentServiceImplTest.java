package com.campus.groupbuy.service;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.PaymentCallbackRequest;
import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.entity.GroupOrder;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.mapper.PaymentRecordMapper;
import com.campus.groupbuy.service.impl.PaymentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("支付回调：验签、活动状态、付款即待提货与幂等")
class PaymentServiceImplTest {

    @Mock private GroupOrderMapper orderMapper;
    @Mock private GroupActivityMapper activityMapper;
    @Mock private PaymentRecordMapper paymentRecordMapper;
    @Mock private CommissionService commissionService;

    @InjectMocks private PaymentServiceImpl paymentService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(paymentService, "paySecret", "test-secret");
    }

    private PaymentCallbackRequest req(String sign) {
        PaymentCallbackRequest r = new PaymentCallbackRequest();
        r.setOrderId(1L);
        r.setOutTradeNo("PAY00000001");
        r.setAmount(new BigDecimal("9.90"));
        r.setSign(sign);
        return r;
    }

    private GroupOrder order() {
        GroupOrder order = new GroupOrder();
        order.setId(1L);
        order.setActivityId(2L);
        order.setAmount(new BigDecimal("9.90"));
        order.setStatus(0);
        return order;
    }

    private GroupActivity activity(int status) {
        GroupActivity activity = new GroupActivity();
        activity.setId(2L);
        activity.setStatus(status);
        activity.setTargetCount(5);
        activity.setGrouped(0);
        activity.setStartTime(LocalDateTime.now().minusHours(1));
        activity.setEndTime(LocalDateTime.now().plusHours(2));
        return activity;
    }

    @Test
    @DisplayName("签名不匹配拒绝回调")
    void badSign() {
        BizException e = assertThrows(BizException.class, () -> paymentService.callback(req("bad")));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
        verify(orderMapper, never()).markPaid(anyLong());
    }

    @Test
    @DisplayName("订单不存在")
    void orderNotFound() {
        String sign = paymentService.sign(1L, "PAY00000001", "9.90");
        when(orderMapper.selectById(1L)).thenReturn(null);
        BizException e = assertThrows(BizException.class, () -> paymentService.callback(req(sign)));
        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getCode());
    }

    @Test
    @DisplayName("金额不一致拒绝")
    void amountMismatch() {
        GroupOrder order = new GroupOrder();
        order.setId(1L);
        order.setAmount(new BigDecimal("19.90"));
        when(orderMapper.selectById(1L)).thenReturn(order);
        String sign = paymentService.sign(1L, "PAY00000001", "9.90");
        BizException e = assertThrows(BizException.class, () -> paymentService.callback(req(sign)));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
    }

    @Test
    @DisplayName("活动已终止时关闭支付通道")
    void activityTerminated() {
        when(orderMapper.selectById(1L)).thenReturn(order());
        when(activityMapper.selectById(2L)).thenReturn(activity(3));
        String sign = paymentService.sign(1L, "PAY00000001", "9.90");
        BizException e = assertThrows(BizException.class, () -> paymentService.callback(req(sign)));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), e.getCode());
        verify(paymentRecordMapper, never()).insert(any());
    }

    @Test
    @DisplayName("活动未开始时拒绝支付")
    void activityPending() {
        GroupActivity pending = activity(0);
        pending.setStartTime(LocalDateTime.now().plusHours(1));
        when(orderMapper.selectById(1L)).thenReturn(order());
        when(activityMapper.selectById(2L)).thenReturn(pending);
        String sign = paymentService.sign(1L, "PAY00000001", "9.90");
        BizException e = assertThrows(BizException.class, () -> paymentService.callback(req(sign)));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), e.getCode());
        verify(paymentRecordMapper, never()).insert(any());
    }

    @Test
    @DisplayName("重复回调幂等返回，不改二次状态")
    void duplicateCallback() {
        when(orderMapper.selectById(1L)).thenReturn(order());
        when(activityMapper.selectById(2L)).thenReturn(activity(1));
        when(paymentRecordMapper.insert(any())).thenThrow(new DuplicateKeyException("uk_out_trade_no"));
        String sign = paymentService.sign(1L, "PAY00000001", "9.90");
        paymentService.callback(req(sign));
        verify(orderMapper, never()).markPaid(anyLong());
    }

    @Test
    @DisplayName("付款成功但还没凑满成团人数：订单停在拼团中，不计提佣金")
    void callbackKeepsGrouping() {
        when(orderMapper.selectById(1L)).thenReturn(order());
        when(activityMapper.selectById(2L)).thenReturn(activity(1));
        when(paymentRecordMapper.insert(any())).thenReturn(1);
        when(orderMapper.markPaid(1L)).thenReturn(1);
        when(orderMapper.countPaid(2L)).thenReturn(2);
        String sign = paymentService.sign(1L, "PAY00000001", "9.90");
        paymentService.callback(req(sign));
        verify(orderMapper, never()).casStatus(anyLong(), any(), any());
        verify(orderMapper, never()).promotePaidToReady(anyLong());
        verify(commissionService, never()).issueForActivity(anyLong());
    }

    @Test
    @DisplayName("付款后人数达到目标：活动标记成团，已付款订单整体转待提货")
    void callbackFormsGroup() {
        when(orderMapper.selectById(1L)).thenReturn(order());
        when(activityMapper.selectById(2L)).thenReturn(activity(1));
        when(paymentRecordMapper.insert(any())).thenReturn(1);
        when(orderMapper.markPaid(1L)).thenReturn(1);
        when(orderMapper.countPaid(2L)).thenReturn(5);
        String sign = paymentService.sign(1L, "PAY00000001", "9.90");
        paymentService.callback(req(sign));
        verify(activityMapper).markGrouped(2L);
        verify(orderMapper).promotePaidToReady(2L);
        verify(commissionService).issueForActivity(2L);
    }

    @Test
    @DisplayName("已成团的活动再付款：直接进入待提货并计提佣金")
    void payAfterGrouped() {
        GroupActivity grouped = activity(1);
        grouped.setGrouped(1);
        when(orderMapper.selectById(1L)).thenReturn(order());
        when(activityMapper.selectById(2L)).thenReturn(grouped);
        when(paymentRecordMapper.insert(any())).thenReturn(1);
        when(orderMapper.markPaid(1L)).thenReturn(1);
        String sign = paymentService.sign(1L, "PAY00000001", "9.90");
        paymentService.callback(req(sign));
        verify(orderMapper).casStatus(1L, 1, 2);
        verify(commissionService).issueForActivity(2L);
    }

    @Test
    @DisplayName("订单状态已变更时抛异常回滚支付流水")
    void markPaidConflict() {
        when(orderMapper.selectById(1L)).thenReturn(order());
        when(activityMapper.selectById(2L)).thenReturn(activity(1));
        when(paymentRecordMapper.insert(any())).thenReturn(1);
        when(orderMapper.markPaid(1L)).thenReturn(0);
        String sign = paymentService.sign(1L, "PAY00000001", "9.90");
        BizException e = assertThrows(BizException.class, () -> paymentService.callback(req(sign)));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), e.getCode());
        verify(orderMapper, never()).casStatus(anyLong(), any(), any());
        verify(commissionService, never()).issueForActivity(anyLong());
    }
}
