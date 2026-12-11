package com.campus.groupbuy.service;

import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.entity.GroupOrder;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.mapper.RefundRecordMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("成团判定与失败退款")
class SettleServiceTest {

    @Mock private GroupActivityMapper activityMapper;
    @Mock private GroupOrderMapper orderMapper;
    @Mock private RefundRecordMapper refundRecordMapper;
    @Mock private ActivityService activityService;
    @Mock private CommissionService commissionService;
    @InjectMocks private SettleService settleService;

    private GroupActivity activity;

    private GroupActivity build(int status, int target, LocalDateTime end) {
        GroupActivity a = new GroupActivity();
        a.setId(1L);
        a.setStatus(status);
        a.setTargetCount(target);
        a.setEndTime(end);
        a.setStartTime(end.minusDays(2));
        return a;
    }

    @Test
    @DisplayName("支付人数不足不成团")
    void notEnough() {
        activity = build(1, 3, LocalDateTime.now().plusDays(1));
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(orderMapper.countPaid(1L)).thenReturn(2);
        settleService.trySettle(1L);
        verify(activityMapper, never()).casStatus(anyLong(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("达到成团人数置为已成团并推进订单")
    void settleSuccess() {
        activity = build(1, 2, LocalDateTime.now().plusDays(1));
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(orderMapper.countPaid(1L)).thenReturn(2);
        when(activityMapper.casStatus(1L, 1, 2)).thenReturn(1);
        settleService.trySettle(1L);
        verify(orderMapper).promoteToPickup(1L);
        verify(commissionService).issueForActivity(1L);
        verify(activityService).evictCache(1L);
    }

    @Test
    @DisplayName("未成团活动退款并把订单置为已退款")
    void failAndRefund() {
        GroupOrder order = new GroupOrder();
        order.setId(9L);
        order.setStatus(1);
        order.setAmount(new BigDecimal("9.90"));
        when(activityMapper.casStatus(1L, 1, 3)).thenReturn(1);
        when(orderMapper.selectRefundable(1L)).thenReturn(List.of(order));

        settleService.failAndRefund(1L);
        verify(orderMapper).cancelUnpaidByActivity(1L);
        verify(refundRecordMapper).insert(any());
        verify(orderMapper).casStatus(9L, 1, 5);
    }
}
