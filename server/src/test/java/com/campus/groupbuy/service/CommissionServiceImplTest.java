package com.campus.groupbuy.service;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.mapper.CommissionMapper;
import com.campus.groupbuy.service.impl.CommissionServiceImpl;
import com.campus.groupbuy.vo.CommissionSummaryVO;
import com.campus.groupbuy.vo.CommissionVO;
import com.github.pagehelper.PageHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 佣金服务单元测试：这一层主要是薄封装，重点验证「按谁的口径查」——
 * 团长端必须锁到自己 userId，平台端才是全量；计提/结算/作废三个动作要真的打到 Mapper。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("佣金计提与结算")
class CommissionServiceImplTest {

    private static final long LEADER_ID = 9L;

    @Mock private CommissionMapper commissionMapper;
    @InjectMocks private CommissionServiceImpl commissionService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(LEADER_ID, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        PageHelper.clearPage();
    }

    @Test
    @DisplayName("成团后按活动计提佣金")
    void issueForActivity() {
        when(commissionMapper.issueForActivity(74L)).thenReturn(6);
        commissionService.issueForActivity(74L);
        verify(commissionMapper).issueForActivity(74L);
    }

    @Test
    @DisplayName("支付成功结算该单佣金")
    void settleByOrder() {
        commissionService.settleByOrder(500L);
        verify(commissionMapper).settleByOrder(500L);
    }

    @Test
    @DisplayName("退款后退回佣金")
    void voidByOrder() {
        commissionService.voidByOrder(500L);
        verify(commissionMapper).voidByOrder(500L);
    }

    @Test
    @DisplayName("团长看自己的佣金汇总，只查自己")
    void summaryOfLeader() {
        CommissionSummaryVO vo = new CommissionSummaryVO();
        when(commissionMapper.summaryOfLeader(LEADER_ID)).thenReturn(vo);

        assertEquals(vo, commissionService.summaryOfLeader());
        verify(commissionMapper).summaryOfLeader(LEADER_ID);
    }

    @Test
    @DisplayName("团长佣金明细分页，按自己 userId 过滤")
    void pageMineLeader() {
        CommissionVO row = new CommissionVO();
        when(commissionMapper.pageByLeader(LEADER_ID, 0)).thenReturn(List.of(row));

        PageResult<CommissionVO> page = commissionService.pageMineLeader(0, 1, 10);

        assertEquals(1, page.getList().size());
        verify(commissionMapper).pageByLeader(LEADER_ID, 0);
    }

    @Test
    @DisplayName("平台看全量汇总与排行")
    void summaryAllAndRank() {
        CommissionSummaryVO vo = new CommissionSummaryVO();
        when(commissionMapper.summaryAll()).thenReturn(vo);
        when(commissionMapper.rank()).thenReturn(List.of(vo));

        assertEquals(vo, commissionService.summaryAll());
        assertEquals(1, commissionService.rank().size());
        verify(commissionMapper).summaryAll();
        verify(commissionMapper).rank();
    }

    @Test
    @DisplayName("平台佣金明细分页不分团长")
    void pageAll() {
        CommissionVO row = new CommissionVO();
        when(commissionMapper.pageAll(null)).thenReturn(List.of(row));

        PageResult<CommissionVO> page = commissionService.pageAll(null, 1, 10);

        assertEquals(1, page.getList().size());
        verify(commissionMapper).pageAll(null);
    }
}
