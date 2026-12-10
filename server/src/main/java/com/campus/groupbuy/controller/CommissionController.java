package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.PageQuery;
import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.service.CommissionService;
import com.campus.groupbuy.vo.CommissionSummaryVO;
import com.campus.groupbuy.vo.CommissionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "12 团长佣金")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CommissionController {

    private final CommissionService commissionService;

    @Operation(summary = "团长：佣金汇总")
    @GetMapping("/leader/commissions/summary")
    @PreAuthorize("hasRole('LEADER')")
    public Result<CommissionSummaryVO> leaderSummary() {
        return Result.ok(commissionService.summaryOfLeader());
    }

    @Operation(summary = "团长：佣金明细")
    @GetMapping("/leader/commissions")
    @PreAuthorize("hasRole('LEADER')")
    public Result<PageResult<CommissionVO>> leaderPage(@RequestParam(required = false) Integer status,
                                                       PageQuery page) {
        return Result.ok(commissionService.pageMineLeader(status, page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "后台：全平台佣金汇总")
    @GetMapping("/admin/commissions/summary")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<CommissionSummaryVO> adminSummary() {
        return Result.ok(commissionService.summaryAll());
    }

    @Operation(summary = "后台：全平台佣金明细")
    @GetMapping("/admin/commissions")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<CommissionVO>> adminPage(@RequestParam(required = false) Integer status,
                                                      PageQuery page) {
        return Result.ok(commissionService.pageAll(status, page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "后台：团长佣金排行")
    @GetMapping("/admin/commissions/rank")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<List<CommissionSummaryVO>> rank() {
        return Result.ok(commissionService.rank());
    }
}
