package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.PaymentCallbackRequest;
import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.entity.GroupOrder;
import com.campus.groupbuy.entity.PaymentRecord;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.mapper.PaymentRecordMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.CommissionService;
import com.campus.groupbuy.service.PaymentService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    /** 活动状态：待开始 / 进行中 / 已结束 / 已终止 */
    private static final int ACTIVITY_PENDING = 0;
    private static final int ACTIVITY_TERMINATED = 3;

    private final GroupOrderMapper orderMapper;
    private final GroupActivityMapper activityMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final CommissionService commissionService;

    /** 生产环境由 PAY_SECRET 环境变量注入；未配置时启动期生成临时密钥，不落盘、不进仓库 */
    @Value("${app.pay.secret:}")
    private String paySecret;

    @PostConstruct
    void initPaySecret() {
        if (paySecret == null || paySecret.isBlank()) {
            paySecret = UUID.randomUUID().toString().replace("-", "");
            log.warn("未配置 PAY_SECRET，已生成本次启动的临时支付密钥（重启后旧签名失效），仅适用于本机演示");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void callback(PaymentCallbackRequest request) {
        // 1. 验签：签名不对直接拒绝，防止伪造回调
        String expected = sign(request.getOrderId(), request.getOutTradeNo(),
                request.getAmount().toPlainString());
        if (!expected.equalsIgnoreCase(request.getSign())) {
            throw new BizException(ResultCode.PARAM_ERROR, "回调验签失败");
        }

        GroupOrder order = orderMapper.selectById(request.getOrderId());
        if (order == null) {
            throw new BizException(ResultCode.NOT_FOUND, "订单不存在");
        }
        if (order.getAmount().compareTo(request.getAmount()) != 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "回调金额与订单金额不一致");
        }

        // 2. 活动状态校验：已终止的活动不再接受支付，避免为死掉的团收款
        GroupActivity activity = activityMapper.selectById(order.getActivityId());
        if (activity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "活动不存在");
        }
        if (activity.getStatus() == ACTIVITY_TERMINATED) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "活动已终止，支付通道已关闭");
        }
        if (activity.getStatus() == ACTIVITY_PENDING
                && LocalDateTime.now().isBefore(activity.getStartTime())) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "活动尚未开始，不能支付");
        }

        // 3. 幂等：以 out_trade_no 唯一索引为物理保障，重复回调直接返回成功
        PaymentRecord record = new PaymentRecord();
        record.setOrderId(order.getId());
        record.setOutTradeNo(request.getOutTradeNo());
        record.setAmount(request.getAmount());
        record.setPayStatus(1);
        record.setCallbackTime(LocalDateTime.now());
        try {
            paymentRecordMapper.insert(record);
        } catch (DuplicateKeyException e) {
            log.warn("重复支付回调，已幂等忽略 outTradeNo={}", request.getOutTradeNo());
            return;
        }

        // 4. 状态机：只有待支付才能变已支付；影响行数为 0 说明状态已变更，抛异常回滚支付流水
        int rows = orderMapper.markPaid(order.getId());
        if (rows == 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "订单当前不是待支付状态，回调被拒绝");
        }
        log.info("支付成功 orderId={} outTradeNo={} amount={}",
                order.getId(), request.getOutTradeNo(), request.getAmount());

        // 5. 成团判定：付款先落在「已支付（拼团中）」，已付款人数达到成团目标才转「待提货」。
        //    已成团的活动后续再付款，直接进待提货；没成团就一直挂着，到点由定时任务统一退款。
        boolean grouped = activity.getGrouped() != null && activity.getGrouped() == 1;
        if (grouped) {
            orderMapper.casStatus(order.getId(), 1, 2);
        } else {
            int paid = orderMapper.countPaid(order.getActivityId());
            if (paid >= activity.getTargetCount()) {
                activityMapper.markGrouped(order.getActivityId());
                // 本单和之前已付款的订单一起转待提货，团长才能凭核销码发货
                orderMapper.promotePaidToReady(order.getActivityId());
                grouped = true;
                log.info("成团 activityId={} 已付款人数={} 目标={}",
                        order.getActivityId(), paid, activity.getTargetCount());
            }
        }
        // 佣金按成团后的待提货订单计提：没成团不产生佣金
        if (grouped) {
            commissionService.issueForActivity(order.getActivityId());
        }
        log.info("支付成功 orderId={} 已成团={}", order.getId(), grouped);
    }

    @Override
    public String signForCurrentUser(Long orderId, String outTradeNo, BigDecimal amount) {
        Long userId = CurrentUser.id();
        GroupOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(ResultCode.NOT_FOUND, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权为他人订单生成签名");
        }
        if (amount == null || order.getAmount().compareTo(amount) != 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "签名金额与订单金额不一致");
        }
        return sign(orderId, outTradeNo, amount.toPlainString());
    }

    @Override
    public String sign(Long orderId, String outTradeNo, String amount) {
        String raw = orderId + "|" + outTradeNo + "|" + amount + "|" + paySecret;
        return DigestUtils.md5DigestAsHex(raw.getBytes(StandardCharsets.UTF_8));
    }
}
