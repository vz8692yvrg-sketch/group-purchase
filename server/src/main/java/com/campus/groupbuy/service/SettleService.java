package com.campus.groupbuy.service;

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
 * 活动开收团与终止退款
 *
 * 业务口径（限时 + 限量 + 成团门槛）：
 * 1. 团长开团后进入时间窗，居民全程可参团，闸门是库存和倒计时；
 * 2. 付款先记「已支付（拼团中）」，已付款人数达到 target_count 才成团，订单转「待提货」，团长才能核销；
 * 3. 倒计时结束仍未成团：已付款订单逐单原路退款，未付款订单关闭并释放库存；
 * 4. 团长 / 管理员提前终止（1 → 3）同样逐单退款，复用同一套结算逻辑。
 *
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

    /** 每 30 秒扫描一次：待开始→进行中、到点→正常收团 */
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
            finish(activity.getId());
        }
    }

    /**
     * 到点正常收团，按成团门槛结算：
     * 1. 已付款人数 ≥ 成团人数 → 整场转「待提货」，团长可以核销；
     * 2. 没凑够 → 已付款订单逐单原路退款、回补库存、佣金作废，订单置为已退款；
     * 3. 两种情况都要关掉没付钱的占位单并释放库存。
     *
     * @return true 表示本次调用完成了 1→2 的状态变更；false 表示状态已被其他线程变更
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean finish(Long activityId) {
        GroupActivity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            return false;
        }
        int rows = activityMapper.casStatus(activityId, 1, 2);
        if (rows == 0) {
            return false;
        }
        // 未支付订单到期作废：先统计占用的件数，回补 sold，再关单释放一人一单占位
        int unpaidQty = orderMapper.sumUnpaidQuantity(activityId);
        int closed = orderMapper.cancelUnpaidByActivity(activityId);
        if (unpaidQty > 0) {
            activityMapper.releaseStock(activityId, unpaidQty);
        }

        int target = activity.getTargetCount() == null ? 0 : activity.getTargetCount();
        int paidCount = orderMapper.countPaidByActivity(activityId);
        if (target > 0 && paidCount >= target) {
            // 到点刚好凑够人数，同样算成团
            int promoted = orderMapper.promoteAllToPickup(activityId);
            commissionService.issueForActivity(activityId);
            activityService.evictCache(activityId);
            log.info("活动到点收团并成团 activityId={} 已付款={}/{} 转待提货={} 关闭未支付订单={}",
                    activityId, paidCount, target, promoted, closed);
            return true;
        }

        // 没凑够人数：已付款的钱原路退回，库存与佣金一起回滚
        List<GroupOrder> orders = orderMapper.selectRefundable(activityId);
        int refundQty = 0;
        for (GroupOrder order : orders) {
            RefundRecord refund = new RefundRecord();
            refund.setOrderId(order.getId());
            refund.setActivityId(activityId);
            refund.setAmount(order.getAmount());
            refund.setStatus(1);
            refund.setReason("到点未凑够 " + target + " 人成团，系统自动退款");
            refundRecordMapper.insert(refund);
            if (orderMapper.casStatus(order.getId(), order.getStatus(), 5) > 0) {
                refundQty += order.getQuantity() == null ? 0 : order.getQuantity();
            }
            commissionService.voidByOrder(order.getId());
        }
        if (refundQty > 0) {
            activityMapper.releaseStock(activityId, refundQty);
        }
        activityService.evictCache(activityId);
        log.warn("活动到点未成团，已退款 activityId={} 已付款={}/{} 退款单数={} 回补库存={} 关闭未支付订单={}",
                activityId, paidCount, target, orders.size(), refundQty, closed);
        return true;
    }

    /** 提前终止：活动置为已终止 + 已支付订单逐单退款 + 未支付订单关闭 */
    @Transactional(rollbackFor = Exception.class)
    public boolean failAndRefund(Long activityId) {
        return failAndRefund(activityId, "活动被提前终止，系统自动退款");
    }

    /**
     * 终止结算（可指定退款原因）：团长 / 管理员提前终止活动走这里，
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
        // 先关闭未支付订单：活动已终止，这些订单不能再支付，占位与库存都要释放
        int unpaidQty = orderMapper.sumUnpaidQuantity(activityId);
        int closedUnpaid = orderMapper.cancelUnpaidByActivity(activityId);
        if (unpaidQty > 0) {
            activityMapper.releaseStock(activityId, unpaidQty);
        }
        List<GroupOrder> orders = orderMapper.selectRefundable(activityId);
        int refundQty = 0;
        for (GroupOrder order : orders) {
            RefundRecord refund = new RefundRecord();
            refund.setOrderId(order.getId());
            refund.setActivityId(activityId);
            refund.setAmount(order.getAmount());
            refund.setStatus(1);
            refund.setReason(reason);
            refundRecordMapper.insert(refund);
            if (orderMapper.casStatus(order.getId(), order.getStatus(), 5) > 0) {
                refundQty += order.getQuantity() == null ? 0 : order.getQuantity();
            }
            // 已成团后终止的场次，佣金已经计提过，这里必须作废，避免团长白拿钱
            commissionService.voidByOrder(order.getId());
        }
        if (refundQty > 0) {
            activityMapper.releaseStock(activityId, refundQty);
        }
        activityService.evictCache(activityId);
        log.warn("活动提前终止，已退款 activityId={} 退款单数={} 回补库存={} 关闭未支付订单={} 原因={}",
                activityId, orders.size(), refundQty, closedUnpaid, reason);
        return true;
    }
}
