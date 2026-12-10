package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.common.StateMachine;
import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.entity.GroupOrder;
import com.campus.groupbuy.entity.PickupPoint;
import com.campus.groupbuy.entity.VerifyRecord;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.mapper.PickupPointMapper;
import com.campus.groupbuy.mapper.VerifyRecordMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.CommissionService;
import com.campus.groupbuy.service.VerifyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerifyServiceImpl implements VerifyService {

    private final GroupOrderMapper orderMapper;
    private final GroupActivityMapper activityMapper;
    private final PickupPointMapper pickupPointMapper;
    private final VerifyRecordMapper verifyRecordMapper;
    private final CommissionService commissionService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void verify(Long orderId, String verifyCode, String clientIp) {
        Long leaderId = CurrentUser.id();
        PickupPoint point = pickupPointMapper.selectByLeader(leaderId);
        if (point == null) {
            throw new BizException(ResultCode.FORBIDDEN, "当前账号未绑定自提点");
        }

        GroupOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(ResultCode.NOT_FOUND, "订单不存在");
        }
        if (!order.getVerifyCode().equals(verifyCode)) {
            throw new BizException(ResultCode.PARAM_ERROR, "核销码不正确");
        }
        if (order.getStatus() == 3) {
            throw new BizException(ResultCode.DUPLICATE, "该订单已核销，请勿重复操作");
        }
        StateMachine.assertOrder(order.getStatus(), 3);
        if (order.getStatus() != 2) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "订单当前不是待提货状态");
        }

        // 团长只能核销自己自提点的订单
        GroupActivity activity = activityMapper.selectById(order.getActivityId());
        if (activity == null || !point.getId().equals(activity.getPickupPointId())) {
            throw new BizException(ResultCode.FORBIDDEN, "该订单不属于你的自提点");
        }

        // 幂等：order_id 唯一索引，重复核销在这里被拒
        VerifyRecord record = new VerifyRecord();
        record.setOrderId(orderId);
        record.setLeaderUserId(leaderId);
        record.setClientIp(clientIp);
        try {
            verifyRecordMapper.insert(record);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.DUPLICATE, "该订单已核销，请勿重复操作");
        }

        int rows = orderMapper.casStatus(orderId, 2, 3);
        if (rows == 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "核销失败，订单状态已变更");
        }
        orderMapper.markVerifyTime(orderId);
        // 提货完成，这一单的团长佣金转为已结算
        commissionService.settleByOrder(orderId);
        log.info("核销成功 orderId={} leaderId={}", orderId, leaderId);
    }
}

