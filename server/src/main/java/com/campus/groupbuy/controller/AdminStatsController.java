package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.OrderQuery;
import com.campus.groupbuy.mapper.RefundRecordMapper;
import com.campus.groupbuy.service.OrderService;
import com.campus.groupbuy.service.StatsService;
import com.campus.groupbuy.vo.LeaderRankVO;
import com.campus.groupbuy.vo.OrderVO;
import com.campus.groupbuy.vo.StatsOverviewVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Tag(name = "06 后台统计")
@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminStatsController {

    private final StatsService statsService;
    private final OrderService orderService;
    private final RefundRecordMapper refundRecordMapper;

    @Operation(summary = "看板：活动数、成团率、GMV、退款额")
    @GetMapping("/overview")
    public Result<StatsOverviewVO> overview() {
        return Result.ok(statsService.overview());
    }

    @Operation(summary = "团长业绩排行")
    @GetMapping("/leaders")
    public Result<List<LeaderRankVO>> leaders(@RequestParam(defaultValue = "10") Integer limit) {
        return Result.ok(statsService.leaderRank(limit));
    }

    @Operation(summary = "全平台订单分页（可按活动、商品名、状态筛选）")
    @GetMapping("/orders")
    public Result<PageResult<OrderVO>> orders(OrderQuery query) {
        return Result.ok(orderService.pageAll(query));
    }

    @Operation(summary = "退款对账明细")
    @GetMapping("/refunds")
    public Result<List<Map<String, Object>>> refunds(@RequestParam Long activityId) {
        return Result.ok(refundRecordMapper.selectByActivity(activityId));
    }

    @Operation(summary = "导出订单明细 Excel")
    @GetMapping("/export")
    public void export(HttpServletResponse response,
                       @RequestParam(required = false) Long activityId) throws IOException {
        statsService.export(response, activityId);
    }
}
