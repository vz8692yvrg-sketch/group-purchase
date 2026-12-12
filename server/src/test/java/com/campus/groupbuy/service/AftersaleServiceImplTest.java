package com.campus.groupbuy.service;

import com.campus.groupbuy.common.BizException;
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
import com.campus.groupbuy.service.impl.AftersaleServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 售后业务单元测试：纯 Mockito，不连库。
 * 重点是两条链路——驳回只留痕不动钱；通过必须一次做全：置退款、流水、回补库存、退券、作废佣金。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("售后申请与审核")
class AftersaleServiceImplTest {

    private static final long USER_ID = 7L;
    private static final long ORDER_ID = 500L;
    private static final long ACTIVITY_ID = 74L;

    @Mock private RefundApplyMapper refundApplyMapper;
    @Mock private GroupOrderMapper orderMapper;
    @Mock private GroupActivityMapper activityMapper;
    @Mock private RefundRecordMapper refundRecordMapper;
    @Mock private UserCouponMapper userCouponMapper;
    @Mock private CommissionMapper commissionMapper;
    @Mock private ActivityService activityService;
    @InjectMocks private AftersaleServiceImpl aftersaleService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_ID, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private GroupOrder order(int status, long ownerId) {
        GroupOrder o = new GroupOrder();
        o.setId(ORDER_ID);
        o.setUserId(ownerId);
        o.setActivityId(ACTIVITY_ID);
        o.setStatus(status);
        o.setAmount(new BigDecimal("29.80"));
        o.setQuantity(2);
        return o;
    }

    private RefundApply apply(int status) {
        RefundApply a = new RefundApply();
        a.setId(88L);
        a.setOrderId(ORDER_ID);
        a.setUserId(USER_ID);
        a.setActivityId(ACTIVITY_ID);
        a.setAmount(new BigDecimal("29.80"));
        a.setStatus(status);
        return a;
    }

    private RefundApplyRequest applyRequest(String reason) {
        RefundApplyRequest r = new RefundApplyRequest();
        r.setOrderId(ORDER_ID);
        r.setReason(reason);
        return r;
    }

    private RefundAuditRequest auditRequest(boolean pass, String remark) {
        RefundAuditRequest r = new RefundAuditRequest();
        r.setPass(pass);
        r.setRemark(remark);
        return r;
    }

    // ---------------- 居民申请 ----------------

    @Test
    @DisplayName("订单号为空 → 40001")
    void applyRejectsMissingOrder() {
        RefundApplyRequest request = new RefundApplyRequest();
        request.setReason("不想要了");
        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.apply(request));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
        verify(orderMapper, never()).selectById(anyLong());
    }

    @Test
    @DisplayName("原因留空 → 40001")
    void applyRejectsBlankReason() {
        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.apply(applyRequest("   ")));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("拿别人的订单号申请 → 40301")
    void applyRejectsOthersOrder() {
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(1, 999L));
        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.apply(applyRequest("不想要了")));
        assertEquals(ResultCode.FORBIDDEN.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("已核销的订单申请售后 → 40901")
    void applyRejectsVerifiedOrder() {
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(3, USER_ID));
        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.apply(applyRequest("不想要了")));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("同一订单重复申请 → 40902")
    void applyRejectsDuplicate() {
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(2, USER_ID));
        when(refundApplyMapper.selectByOrder(ORDER_ID)).thenReturn(apply(0));

        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.apply(applyRequest("不想要了")));
        assertEquals(ResultCode.DUPLICATE.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("待提货订单申请成功 → 申请金额取自订单实付")
    void applyOk() {
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(2, USER_ID));
        when(refundApplyMapper.insert(any(RefundApply.class))).thenAnswer(inv -> {
            RefundApply a = inv.getArgument(0);
            a.setId(88L);
            return 1;
        });

        assertEquals(88L, aftersaleService.apply(applyRequest("  不想要了  ")));

        ArgumentCaptor<RefundApply> captor = ArgumentCaptor.forClass(RefundApply.class);
        verify(refundApplyMapper).insert(captor.capture());
        assertEquals(new BigDecimal("29.80"), captor.getValue().getAmount());
        assertEquals("不想要了", captor.getValue().getReason());
        assertEquals(ACTIVITY_ID, captor.getValue().getActivityId());
    }

    // ---------------- 管理员审核 ----------------

    @Test
    @DisplayName("审核不存在的申请 → 40401")
    void auditMissingApply() {
        when(refundApplyMapper.selectById(88L)).thenReturn(null);
        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.audit(88L, auditRequest(true, null)));
        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("重复审核 → 40901")
    void auditAlreadyHandled() {
        when(refundApplyMapper.selectById(88L)).thenReturn(apply(1));
        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.audit(88L, auditRequest(true, null)));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("驳回 → 只改状态，不动库存、不退券、不作废佣金")
    void auditRejectOnlyMarksStatus() {
        when(refundApplyMapper.selectById(88L)).thenReturn(apply(0));
        when(refundApplyMapper.audit(88L, 2, USER_ID, "包装完好，不符合退款")).thenReturn(1);

        aftersaleService.audit(88L, auditRequest(false, "包装完好，不符合退款"));

        verify(refundApplyMapper).audit(88L, 2, USER_ID, "包装完好，不符合退款");
        verify(orderMapper, never()).casStatus(anyLong(), anyInt(), anyInt());
        verify(activityMapper, never()).releaseStock(anyLong(), anyInt());
        verify(userCouponMapper, never()).releaseByOrder(anyLong());
        verify(commissionMapper, never()).voidByOrder(anyLong());
    }

    @Test
    @DisplayName("通过但订单不存在 → 40401")
    void auditPassMissingOrder() {
        when(refundApplyMapper.selectById(88L)).thenReturn(apply(0));
        when(orderMapper.selectById(ORDER_ID)).thenReturn(null);
        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.audit(88L, auditRequest(true, "同意")));
        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("通过但订单已核销 → 40901")
    void auditPassVerifiedOrder() {
        when(refundApplyMapper.selectById(88L)).thenReturn(apply(0));
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(3, USER_ID));
        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.audit(88L, auditRequest(true, "同意")));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("通过时被其他管理员抢先处理 → 40901")
    void auditPassConflict() {
        when(refundApplyMapper.selectById(88L)).thenReturn(apply(0));
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(2, USER_ID));
        when(refundApplyMapper.audit(88L, 1, USER_ID, "同意")).thenReturn(0);

        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.audit(88L, auditRequest(true, "同意")));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("订单状态在审核期间被改动 → 40901，且不写退款流水")
    void auditPassOrderStatusChanged() {
        when(refundApplyMapper.selectById(88L)).thenReturn(apply(0));
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(2, USER_ID));
        when(refundApplyMapper.audit(88L, 1, USER_ID, "同意")).thenReturn(1);
        when(orderMapper.casStatus(ORDER_ID, 2, 5)).thenReturn(0);

        BizException ex = assertThrows(BizException.class,
                () -> aftersaleService.audit(88L, auditRequest(true, "同意")));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), ex.getCode());
        verify(refundRecordMapper, never()).insert(any(RefundRecord.class));
        verify(activityMapper, never()).releaseStock(anyLong(), anyInt());
    }

    @Test
    @DisplayName("审核通过 → 退款流水 + 回补库存 + 清缓存 + 退券 + 作废佣金，一步不少")
    void auditPassFullFlow() {
        when(refundApplyMapper.selectById(88L)).thenReturn(apply(0));
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(2, USER_ID));
        when(refundApplyMapper.audit(88L, 1, USER_ID, "同意退款")).thenReturn(1);
        when(orderMapper.casStatus(ORDER_ID, 2, 5)).thenReturn(1);

        aftersaleService.audit(88L, auditRequest(true, "同意退款"));

        ArgumentCaptor<RefundRecord> captor = ArgumentCaptor.forClass(RefundRecord.class);
        verify(refundRecordMapper).insert(captor.capture());
        assertEquals(ORDER_ID, captor.getValue().getOrderId());
        assertEquals(new BigDecimal("29.80"), captor.getValue().getAmount());

        verify(activityMapper).releaseStock(ACTIVITY_ID, 2);
        verify(activityService).evictCache(ACTIVITY_ID);
        verify(userCouponMapper).releaseByOrder(ORDER_ID);
        verify(commissionMapper).voidByOrder(ORDER_ID);
    }

    @Test
    @DisplayName("待办数量直接取 Mapper 统计")
    void pendingCount() {
        when(refundApplyMapper.countPending()).thenReturn(3);
        assertEquals(3, aftersaleService.pendingCount());
        verify(refundApplyMapper).countPending();
    }
}
