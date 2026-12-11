package com.campus.groupbuy.service;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.entity.GroupOrder;
import com.campus.groupbuy.entity.RefundRecord;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.mapper.RefundRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 成团判定与到期结算
 * 说明：按任务书"延迟任务或定时扫描，二者需说明取舍"，本系统选择定时扫描——
 * 单机部署、活动量级千级，30 秒一轮的扫描成本远低于引入 MQ 的运维成本。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SettleService {

    private final GroupActivityMapper activityMapper;
    private final GroupOrderMapper orderMapper;
    private final RefundRecordMapper refundRecordMapper;
    private final ActivityService activityService;
    private final CommissionService commissionService;

    /** 支付回调后即时判定：支付人数达标即置为已成团 */
    @Transactional(rollbackFor = Exception.class)
    public void trySettle(Long activityId) {
        GroupActivity activity = activityMapper.selectById(activityId);
        if (activity == null || activity.getStatus() != 1) {
            return;
        }
        int paid = orderMapper.countPaid(activityId);
        if (paid < activity.getTargetCount()) {
            return;
        }
        int rows = activityMapper.casStatus(activityId, 1, 2);
        if (rows == 0) {
            return;
        }
        orderMapper.promoteToPickup(activityId);
        // 成团即按自提点佣金比例给团长计提，核销后结算、退款则作废
        commissionService.issueForActivity(activityId);
        activityService.evictCache(activityId);
        log.info("活动已成团 activityId={} 支付人数={}", activityId, paid);
    }

    /** 每 30 秒扫描一次：待开始→进行中、到期→成团或失败退款 */
    @Scheduled(fixedDelay = 30000, initialDelay = 15000)
    public void scan() {
        LocalDateTime now = LocalDateTime.now();
        for (GroupActivity activity : activityMapper.selectByStatus(0)) {
            if (!now.isBefore(activity.getStartTime())) {
                activityMapper.casStatus(activity.getId(), 0, 1);
                activityService.evictCache(activity.getId());
                log.info("活动开始 activityId={}", activity.getId());
            }
        }
        for (GroupActivity activity : activityMapper.selectByStatus(1)) {
            if (now.isBefore(activity.getEndTime())) {
                continue;
            }
            int paid = orderMapper.countPaid(activity.getId());
            if (paid >= activity.getTargetCount()) {
                trySettle(activity.getId());
            } else {
                failAndRefund(activity.getId());
            }
        }
    }

    /** 成团失败：活动置失败 + 已支付订单逐单退款 + 未支付订单关闭（到期自动结算入口） */
    @Transactional(rollbackFor = Exception.class)
    public boolean failAndRefund(Long activityId) {
        return failAndRefund(activityId, "活动到期未成团，系统自动退款");
    }

    /**
     * 成团失败结算（可指定退款原因）：团长 / 管理员提前结束活动也走这里，
     * 保证已支付订单逐单退款、未支付订单关闭，钱和状态一起落地。
     *
     * @return true 表示本次调用完成了 1→3 的状态变更；false 表示状态已被其他线程变更
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean failAndRefund(Long activityId, String reason) {
        int rows = activityMapper.casStatus(activityId, 1, 3);
        if (rows == 0) {
            return false;
        }
        // 先关闭未支付订单：活动已失败，这些订单不能再支付，占位标记也必须释放
        int closedUnpaid = orderMapper.cancelUnpaidByActivity(activityId);
        List<GroupOrder> orders = orderMapper.selectRefundable(activityId);
        for (GroupOrder order : orders) {
            RefundRecord refund = new RefundRecord();
            refund.setOrderId(order.getId());
            refund.setActivityId(activityId);
            refund.setAmount(order.getAmount());
            refund.setStatus(1);
            refund.setReason(reason);
            refundRecordMapper.insert(refund);
            orderMapper.casStatus(order.getId(), order.getStatus(), 5);
        }
        activityService.evictCache(activityId);
        log.warn("活动未成团，已退款 activityId={} 退款单数={} 关闭未支付订单={} 原因={}",
                activityId, orders.size(), closedUnpaid, reason);
        return true;
    }
}

