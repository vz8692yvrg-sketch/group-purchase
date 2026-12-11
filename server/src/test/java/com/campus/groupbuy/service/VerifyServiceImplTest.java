package com.campus.groupbuy.service;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.entity.GroupOrder;
import com.campus.groupbuy.entity.PickupPoint;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.mapper.PickupPointMapper;
import com.campus.groupbuy.mapper.VerifyRecordMapper;
import com.campus.groupbuy.service.impl.VerifyServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("自提核销逻辑")
class VerifyServiceImplTest {

    @Mock private GroupOrderMapper orderMapper;
    @Mock private GroupActivityMapper activityMapper;
    @Mock private PickupPointMapper pickupPointMapper;
    @Mock private VerifyRecordMapper verifyRecordMapper;
    @Mock private CommissionService commissionService;
    @InjectMocks private VerifyServiceImpl verifyService;

    private PickupPoint point;
    private GroupOrder order;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(2L, null, List.of()));

        point = new PickupPoint();
        point.setId(1L);

        order = new GroupOrder();
        order.setId(100L);
        order.setActivityId(1L);
        order.setStatus(2);
        order.setVerifyCode("V123456");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("团长未绑定自提点不能核销")
    void noPickupPoint() {
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(null);
        BizException e = assertThrows(BizException.class,
                () -> verifyService.verify(100L, "V123456", "127.0.0.1"));
        assertEquals(ResultCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("订单不存在")
    void orderNotFound() {
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(point);
        when(orderMapper.selectById(100L)).thenReturn(null);
        BizException e = assertThrows(BizException.class,
                () -> verifyService.verify(100L, "V123456", "127.0.0.1"));
        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getCode());
    }

    @Test
    @DisplayName("核销码错误")
    void wrongCode() {
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(point);
        when(orderMapper.selectById(100L)).thenReturn(order);
        BizException e = assertThrows(BizException.class,
                () -> verifyService.verify(100L, "WRONG", "127.0.0.1"));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
    }

    @Test
    @DisplayName("已核销订单重复核销返回幂等提示")
    void alreadyVerified() {
        order.setStatus(3);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(point);
        when(orderMapper.selectById(100L)).thenReturn(order);
        BizException e = assertThrows(BizException.class,
                () -> verifyService.verify(100L, "V123456", "127.0.0.1"));
        assertEquals(ResultCode.DUPLICATE.getCode(), e.getCode());
    }

    @Test
    @DisplayName("跨自提点核销被拒绝")
    void otherPointOrder() {
        GroupActivity activity = new GroupActivity();
        activity.setId(1L);
        activity.setPickupPointId(9L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(point);
        when(orderMapper.selectById(100L)).thenReturn(order);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        BizException e = assertThrows(BizException.class,
                () -> verifyService.verify(100L, "V123456", "127.0.0.1"));
        assertEquals(ResultCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("唯一索引命中视为重复核销")
    void duplicateKey() {
        GroupActivity activity = new GroupActivity();
        activity.setId(1L);
        activity.setPickupPointId(1L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(point);
        when(orderMapper.selectById(100L)).thenReturn(order);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(verifyRecordMapper.insert(any())).thenThrow(new DuplicateKeyException("uk_order_id"));
        BizException e = assertThrows(BizException.class,
                () -> verifyService.verify(100L, "V123456", "127.0.0.1"));
        assertEquals(ResultCode.DUPLICATE.getCode(), e.getCode());
    }

    @Test
    @DisplayName("正常核销推进订单状态为已核销")
    void success() {
        GroupActivity activity = new GroupActivity();
        activity.setId(1L);
        activity.setPickupPointId(1L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(point);
        when(orderMapper.selectById(100L)).thenReturn(order);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(verifyRecordMapper.insert(any())).thenReturn(1);
        when(orderMapper.casStatus(100L, 2, 3)).thenReturn(1);

        verifyService.verify(100L, "V123456", "127.0.0.1");
        verify(orderMapper).markVerifyTime(100L);
        verify(commissionService).settleByOrder(100L);
    }

    @Test
    @DisplayName("并发下 CAS 失败抛出状态冲突")
    void casFailed() {
        GroupActivity activity = new GroupActivity();
        activity.setId(1L);
        activity.setPickupPointId(1L);
        when(pickupPointMapper.selectByLeader(2L)).thenReturn(point);
        when(orderMapper.selectById(100L)).thenReturn(order);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(verifyRecordMapper.insert(any())).thenReturn(1);
        when(orderMapper.casStatus(100L, 2, 3)).thenReturn(0);
        BizException e = assertThrows(BizException.class,
                () -> verifyService.verify(100L, "V123456", "127.0.0.1"));
        assertEquals(ResultCode.ILLEGAL_STATE.getCode(), e.getCode());
        verify(orderMapper, never()).markVerifyTime(anyLong());
    }
}
