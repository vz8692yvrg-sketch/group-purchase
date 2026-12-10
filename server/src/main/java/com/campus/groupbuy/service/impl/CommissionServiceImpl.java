package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.mapper.CommissionMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.CommissionService;
import com.campus.groupbuy.vo.CommissionSummaryVO;
import com.campus.groupbuy.vo.CommissionVO;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommissionServiceImpl implements CommissionService {

    private final CommissionMapper commissionMapper;

    @Override
    public void issueForActivity(Long activityId) {
        int rows = commissionMapper.issueForActivity(activityId);
        if (rows > 0) {
            log.info("佣金计提 activityId={} 订单数={}", activityId, rows);
        }
    }

    @Override
    public void settleByOrder(Long orderId) {
        commissionMapper.settleByOrder(orderId);
    }

    @Override
    public void voidByOrder(Long orderId) {
        commissionMapper.voidByOrder(orderId);
    }

    @Override
    public CommissionSummaryVO summaryOfLeader() {
        return commissionMapper.summaryOfLeader(CurrentUser.id());
    }

    @Override
    public PageResult<CommissionVO> pageMineLeader(Integer status, int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<CommissionVO> list = commissionMapper.pageByLeader(CurrentUser.id(), status);
        PageInfo<CommissionVO> info = new PageInfo<>(list);
        return PageResult.of(info.getTotal(), info.getPages(), info.getList());
    }

    @Override
    public CommissionSummaryVO summaryAll() {
        return commissionMapper.summaryAll();
    }

    @Override
    public PageResult<CommissionVO> pageAll(Integer status, int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<CommissionVO> list = commissionMapper.pageAll(status);
        PageInfo<CommissionVO> info = new PageInfo<>(list);
        return PageResult.of(info.getTotal(), info.getPages(), info.getList());
    }

    @Override
    public List<CommissionSummaryVO> rank() {
        return commissionMapper.rank();
    }
}
