package com.campus.groupbuy.service;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.vo.CommissionSummaryVO;
import com.campus.groupbuy.vo.CommissionVO;

import java.util.List;

public interface CommissionService {

    /** 成团时计提该活动全部订单的佣金（幂等） */
    void issueForActivity(Long activityId);

    /** 核销后结算该单佣金 */
    void settleByOrder(Long orderId);

    /** 退款后作废该单佣金 */
    void voidByOrder(Long orderId);

    CommissionSummaryVO summaryOfLeader();

    PageResult<CommissionVO> pageMineLeader(Integer status, int pageNum, int pageSize);

    CommissionSummaryVO summaryAll();

    PageResult<CommissionVO> pageAll(Integer status, int pageNum, int pageSize);

    List<CommissionSummaryVO> rank();
}
