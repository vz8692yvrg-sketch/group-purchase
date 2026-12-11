package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.CommissionRateRequest;
import com.campus.groupbuy.dto.PickupPointUpdateRequest;
import com.campus.groupbuy.entity.PickupPoint;
import com.campus.groupbuy.mapper.PickupPointMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.PickupPointService;
import com.campus.groupbuy.vo.PickupPointVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PickupPointServiceImpl implements PickupPointService {

    private final PickupPointMapper pickupPointMapper;

    @Override
    public PickupPointVO myPoint() {
        PickupPoint point = requireMyPoint();
        PickupPointVO vo = new PickupPointVO();
        vo.setId(point.getId());
        vo.setName(point.getName());
        vo.setAddress(point.getAddress());
        vo.setLeaderUserId(point.getLeaderUserId());
        vo.setStatus(point.getStatus());
        vo.setCommissionRate(point.getCommissionRate());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMyPoint(PickupPointUpdateRequest request) {
        PickupPoint point = requireMyPoint();
        pickupPointMapper.updateInfo(point.getId(), request.getName().trim(), request.getAddress().trim());
        log.info("团长修改自提点 pointId={} leaderId={}", point.getId(), CurrentUser.id());
    }

    @Override
    public List<PickupPointVO> listAll() {
        return pickupPointMapper.selectAllWithLeader();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeCommissionRate(Long pointId, CommissionRateRequest request) {
        requirePoint(pointId);
        pickupPointMapper.updateCommissionRate(pointId, request.getRate());
        log.info("管理员调整佣金比例 pointId={} rate={} operator={}", pointId, request.getRate(), CurrentUser.id());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long pointId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ResultCode.PARAM_ERROR, "状态只能为 0（停用）或 1（营业）");
        }
        requirePoint(pointId);
        pickupPointMapper.updateStatus(pointId, status);
        log.info("管理员变更自提点状态 pointId={} status={} operator={}", pointId, status, CurrentUser.id());
    }

    private PickupPoint requireMyPoint() {
        PickupPoint point = pickupPointMapper.selectByLeader(CurrentUser.id());
        if (point == null) {
            throw new BizException(ResultCode.FORBIDDEN, "当前账号未绑定自提点");
        }
        return point;
    }

    private void requirePoint(Long pointId) {
        if (pickupPointMapper.selectById(pointId) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "自提点不存在");
        }
    }
}