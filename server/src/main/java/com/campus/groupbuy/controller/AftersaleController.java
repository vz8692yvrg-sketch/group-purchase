package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.PageQuery;
import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.RefundApplyRequest;
import com.campus.groupbuy.dto.RefundAuditRequest;
import com.campus.groupbuy.service.AftersaleService;
import com.campus.groupbuy.vo.RefundApplyVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "11 售后")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AftersaleController {

    private final AftersaleService aftersaleService;

    @Operation(summary = "申请售后（本人订单）")
    @PostMapping("/refunds")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    public Result<Long> apply(@RequestBody RefundApplyRequest request) {
        return Result.ok(aftersaleService.apply(request));
    }

    @Operation(summary = "我的售后记录")
    @GetMapping("/refunds/mine")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    public Result<PageResult<RefundApplyVO>> mine(PageQuery page) {
        return Result.ok(aftersaleService.pageMine(page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "后台：售后申请分页")
    @GetMapping("/admin/refunds")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<RefundApplyVO>> page(@RequestParam(required = false) Integer status,
                                                  @RequestParam(required = false) String keyword,
                                                  PageQuery page) {
        return Result.ok(aftersaleService.pageAdmin(status, keyword, page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "后台：审核售后")
    @PostMapping("/admin/refunds/{id}/audit")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> audit(@PathVariable Long id, @RequestBody RefundAuditRequest request) {
        aftersaleService.audit(id, request);
        return Result.ok();
    }

    @Operation(summary = "后台：待审核数量")
    @GetMapping("/admin/refunds/pending-count")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Integer> pending() {
        return Result.ok(aftersaleService.pendingCount());
    }
}
