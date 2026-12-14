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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("到点收团与提前终止退款")
class SettleServiceTest {

    @Mock private GroupActivityMapper activityMapper;
    @Mock private GroupOrderMapper orderMapper;
    @Mock private RefundRecordMapper refundRecordMapper;
    @Mock private ActivityService activityService;
    @Mock private CommissionService commissionService;
    @InjectMocks private SettleService settleService;

    private GroupActivity build(int status, LocalDateTime end) {
        GroupActivity a = new GroupActivity();
        a.setId(1L);
        a.setStatus(status);
        a.setTargetCount(5);
        a.setEndTime(end);
        a.setStartTime(end.minusDays(2));
        return a;
    }

    @Test
    @DisplayName("到点收团：活动置为已结束，关闭未支付订单并回补库存")
    void finishClosesUnpaid() {
        GroupActivity activity = build(1, LocalDateTime.now().minusMinutes(1));
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(activityMapper.casStatus(1L, 1, 2)).thenReturn(1);
        when(orderMapper.sumUnpaidQuantity(1L)).thenReturn(3);
        when(orderMapper.cancelUnpaidByActivity(1L)).thenReturn(2);
        // 未凑够人数，走退款分支（默认 0 人）
        when(orderMapper.countPaidByActivity(1L)).thenReturn(0);

        settleService.finish(1L);

        verify(activityMapper).casStatus(1L, 1, 2);
        verify(orderMapper).cancelUnpaidByActivity(1L);
        verify(activityMapper).releaseStock(1L, 3);
        verify(activityService).evictCache(1L);
    }

    @Test
    @DisplayName("到点已凑够人数：整场转待提货，不退款")
    void finishPromotesWhenReachTarget() {
        GroupActivity activity = build(1, LocalDateTime.now().minusMinutes(1));
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(activityMapper.casStatus(1L, 1, 2)).thenReturn(1);
        when(orderMapper.sumUnpaidQuantity(1L)).thenReturn(0);
        when(orderMapper.countPaidByActivity(1L)).thenReturn(5);
        when(orderMapper.promoteAllToPickup(1L)).thenReturn(5);

        settleService.finish(1L);

        verify(orderMapper).promoteAllToPickup(1L);
        verify(commissionService).issueForActivity(1L);
        verify(refundRecordMapper, never()).insert(any());
    }

    @Test
    @DisplayName("到点没凑够人数：已付款订单逐单退款，回补库存并作废佣金")
    void finishRefundsWhenNotFull() {
        GroupActivity activity = build(1, LocalDateTime.now().minusMinutes(1));
        GroupOrder o1 = new GroupOrder();
        o1.setId(9L);
        o1.setStatus(1);
        o1.setQuantity(2);
        o1.setAmount(new BigDecimal("9.90"));
        GroupOrder o2 = new GroupOrder();
        o2.setId(10L);
        o2.setStatus(2);
        o2.setQuantity(1);
        o2.setAmount(new BigDecimal("4.90"));

        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(activityMapper.casStatus(1L, 1, 2)).thenReturn(1);
        when(orderMapper.sumUnpaidQuantity(1L)).thenReturn(0);
        when(orderMapper.countPaidByActivity(1L)).thenReturn(2);
        when(orderMapper.selectRefundable(1L)).thenReturn(List.of(o1, o2));
        when(orderMapper.casStatus(9L, 1, 5)).thenReturn(1);
        when(orderMapper.casStatus(10L, 2, 5)).thenReturn(1);

        settleService.finish(1L);

        verify(orderMapper, never()).promoteAllToPickup(anyLong());
        verify(refundRecordMapper, times(2)).insert(any());
        verify(orderMapper).casStatus(9L, 1, 5);
        verify(orderMapper).casStatus(10L, 2, 5);
        // 退款后把 2 + 1 件库存还回去
        verify(activityMapper).releaseStock(1L, 3);
        verify(commissionService).voidByOrder(9L);
        verify(commissionService).voidByOrder(10L);
        verify(commissionService, never()).issueForActivity(anyLong());
    }

    @Test
    @DisplayName("没有未支付订单时不回补库存")
    void finishWithoutUnpaid() {
        GroupActivity activity = build(1, LocalDateTime.now().minusMinutes(1));
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(activityMapper.casStatus(1L, 1, 2)).thenReturn(1);
        when(orderMapper.sumUnpaidQuantity(1L)).thenReturn(0);

        settleService.finish(1L);

        verify(activityMapper, never()).releaseStock(anyLong(), anyInt());
    }

    @Test
    @DisplayName("状态已被其他线程变更时不重复结算")
    void finishConflict() {
        GroupActivity activity = build(1, LocalDateTime.now().minusMinutes(1));
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(activityMapper.casStatus(1L, 1, 2)).thenReturn(0);

        settleService.finish(1L);

        verify(orderMapper, never()).cancelUnpaidByActivity(1L);
        verify(activityService, never()).evictCache(1L);
    }

    @Test
    @DisplayName("提前终止：活动置为已终止并逐单退款")
    void failAndRefund() {
        GroupOrder order = new GroupOrder();
        order.setId(9L);
        order.setStatus(2);
        order.setAmount(new BigDecimal("9.90"));
        when(activityMapper.casStatus(1L, 1, 3)).thenReturn(1);
        when(orderMapper.sumUnpaidQuantity(1L)).thenReturn(1);
        when(orderMapper.selectRefundable(1L)).thenReturn(List.of(order));

        settleService.failAndRefund(1L);

        verify(orderMapper).cancelUnpaidByActivity(1L);
        verify(activityMapper).releaseStock(1L, 1);
        verify(refundRecordMapper).insert(any());
        verify(orderMapper).casStatus(9L, 2, 5);
    }

    @Test
    @DisplayName("扫描器把到点的进行中活动收团，未到点的跳过")
    void scanFinishesExpired() {
        GroupActivity expired = build(1, LocalDateTime.now().minusMinutes(1));
        expired.setId(1L);
        when(activityMapper.selectByStatus(0)).thenReturn(List.of());
        when(activityMapper.selectByStatus(1)).thenReturn(List.of(expired));
        when(activityMapper.selectById(1L)).thenReturn(expired);
        when(activityMapper.casStatus(1L, 1, 2)).thenReturn(1);

        settleService.scan();

        verify(activityMapper).casStatus(1L, 1, 2);
    }

    @Test
    @DisplayName("扫描器把到点的待开始活动推进为进行中")
    void scanStartsDue() {
        GroupActivity due = build(0, LocalDateTime.now().plusHours(3));
        due.setStartTime(LocalDateTime.now().minusMinutes(1));
        when(activityMapper.selectByStatus(0)).thenReturn(List.of(due));
        when(activityMapper.selectByStatus(1)).thenReturn(List.of());

        settleService.scan();

        verify(activityMapper).casStatus(1L, 0, 1);
        verify(activityService).evictCache(1L);
    }
}
