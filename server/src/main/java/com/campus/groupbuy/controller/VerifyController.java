package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.OrderQuery;
import com.campus.groupbuy.dto.VerifyRequest;
import com.campus.groupbuy.service.OrderService;
import com.campus.groupbuy.service.VerifyService;
import com.campus.groupbuy.vo.OrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "05 自提核销")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class VerifyController {

    private final OrderService orderService;
    private final VerifyService verifyService;

    @Operation(summary = "本自提点待核销订单")
    @PreAuthorize("hasRole('LEADER')")
    @GetMapping("/verify-tasks")
    public Result<PageResult<OrderVO>> tasks(OrderQuery query) {
        return Result.ok(orderService.verifyTasks(query));
    }

    @Operation(summary = "本自提点居民的参团订单（可按活动、状态筛选）")
    @PreAuthorize("hasRole('LEADER')")
    @GetMapping("/leader/orders")
    public Result<PageResult<OrderVO>> leaderOrders(OrderQuery query) {
        return Result.ok(orderService.pageByPoint(query));
    }

    @Operation(summary = "核销提货（幂等）")
    @PreAuthorize("hasRole('LEADER')")
    @PostMapping("/orders/{id}/verify")
    public Result<Void> verify(@PathVariable Long id,
                               @Valid @RequestBody VerifyRequest request,
                               HttpServletRequest servletRequest) {
        verifyService.verify(id, request.getVerifyCode(), servletRequest.getRemoteAddr());
        return Result.ok();
    }
}
