package com.campus.groupbuy.service;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.dto.RefundApplyRequest;
import com.campus.groupbuy.dto.RefundAuditRequest;
import com.campus.groupbuy.vo.RefundApplyVO;

public interface AftersaleService {

    /** 居民申请售后 */
    Long apply(RefundApplyRequest request);

    /** 我的售后记录 */
    PageResult<RefundApplyVO> pageMine(int pageNum, int pageSize);

    /** 后台售后列表 */
    PageResult<RefundApplyVO> pageAdmin(Integer status, String keyword, int pageNum, int pageSize);

    /** 审核：通过则退款、回补库存、退券、作废佣金；驳回只留痕 */
    void audit(Long id, RefundAuditRequest request);

    int pendingCount();
}
