package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.RefundApplyRequest;
import com.campus.groupbuy.dto.RefundAuditRequest;
import com.campus.groupbuy.entity.GroupOrder;
import com.campus.groupbuy.entity.RefundApply;
import com.campus.groupbuy.entity.RefundRecord;
import com.campus.groupbuy.mapper.CommissionMapper;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.mapper.RefundApplyMapper;
import com.campus.groupbuy.mapper.RefundRecordMapper;
import com.campus.groupbuy.mapper.UserCouponMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.ActivityService;
import com.campus.groupbuy.service.AftersaleService;
import com.campus.groupbuy.vo.RefundApplyVO;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AftersaleServiceImpl implements AftersaleService {

    private final RefundApplyMapper refundApplyMapper;
    private final GroupOrderMapper orderMapper;
    private final GroupActivityMapper activityMapper;
    private final RefundRecordMapper refundRecordMapper;
    private final UserCouponMapper userCouponMapper;
    private final CommissionMapper commissionMapper;
    private final ActivityService activityService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long apply(RefundApplyRequest request) {
        Long userId = CurrentUser.id();
        if (request.getOrderId() == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "订单不能为空");
        }
        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "请填写申请原因");
        }
        GroupOrder order = orderMapper.selectById(request.getOrderId());
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权对该订单申请售后");
        }
        // 只有已支付且还没提货的订单能申请：待成团(1)、待提货(2)
        if (order.getStatus() != 1 && order.getStatus() != 2) {
            throw new BizException(ResultCode.ILLEGAL_STATE,
                    "当前订单状态不支持申请售后（已核销、已取消、已退款的订单不能申请）");
        }
        if (refundApplyMapper.selectByOrder(order.getId()) != null) {
            throw new BizException(ResultCode.DUPLICATE, "该订单已提交过售后申请");
        }
        RefundApply apply = new RefundApply();
        apply.setOrderId(order.getId());
        apply.setUserId(userId);
        apply.setActivityId(order.getActivityId());
        apply.setAmount(order.getAmount());
        apply.setReason(request.getReason().trim());
        try {
            refundApplyMapper.insert(apply);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.DUPLICATE, "该订单已提交过售后申请");
        }
        log.info("售后申请提交 applyId={} orderId={} amount={}", apply.getId(), order.getId(), order.getAmount());
        return apply.getId();
    }

    @Override
    public PageResult<RefundApplyVO> pageMine(int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<RefundApplyVO> list = refundApplyMapper.pageMine(CurrentUser.id());
        PageInfo<RefundApplyVO> info = new PageInfo<>(list);
        return PageResult.of(info.getTotal(), info.getPages(), info.getList());
    }

    @Override
    public PageResult<RefundApplyVO> pageAdmin(Integer status, String keyword, int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<RefundApplyVO> list = refundApplyMapper.pageAdmin(status, keyword);
        PageInfo<RefundApplyVO> info = new PageInfo<>(list);
        return PageResult.of(info.getTotal(), info.getPages(), info.getList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, RefundAuditRequest request) {
        RefundApply apply = refundApplyMapper.selectById(id);
        if (apply == null) {
            throw new BizException(ResultCode.NOT_FOUND, "售后申请不存在");
        }
        if (apply.getStatus() != 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "该申请已审核，不能重复处理");
        }
        boolean pass = request != null && Boolean.TRUE.equals(request.getPass());
        String remark = request == null ? null : request.getRemark();

        if (!pass) {
            // 驳回：只留痕，不动钱和库存
            if (refundApplyMapper.audit(id, 2, CurrentUser.id(), remark) == 0) {
                throw new BizException(ResultCode.ILLEGAL_STATE, "该申请已被其他人处理");
            }
            log.info("售后驳回 applyId={} remark={}", id, remark);
            return;
        }

        GroupOrder order = orderMapper.selectById(apply.getOrderId());
        if (order == null) {
            throw new BizException(ResultCode.NOT_FOUND, "订单不存在");
        }
        if (order.getStatus() != 1 && order.getStatus() != 2) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "订单已核销或已退款，不能通过退款");
        }
        // 1. 申请置为已通过（CAS 防重复审核）
        if (refundApplyMapper.audit(id, 1, CurrentUser.id(), remark) == 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "该申请已被其他人处理");
        }
        // 2. 订单置已退款
        if (orderMapper.casStatus(order.getId(), order.getStatus(), 5) == 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "订单状态已变更，退款失败");
        }
        // 3. 退款流水
        RefundRecord record = new RefundRecord();
        record.setOrderId(order.getId());
        record.setActivityId(order.getActivityId());
        record.setAmount(order.getAmount());
        record.setStatus(1);
        record.setReason("售后审核通过" + (remark == null || remark.isBlank() ? "" : "：" + remark));
        refundRecordMapper.insert(record);
        // 4. 回补活动库存与缓存
        activityMapper.releaseStock(order.getActivityId(), order.getQuantity());
        activityService.evictCache(order.getActivityId());
        // 5. 优惠券退回用户
        userCouponMapper.releaseByOrder(order.getId());
        // 6. 团长佣金作废
        commissionMapper.voidByOrder(order.getId());
        log.info("售后退款通过 applyId={} orderId={} amount={}", id, order.getId(), order.getAmount());
    }

    @Override
    public int pendingCount() {
        return refundApplyMapper.countPending();
    }
}
