package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.CreateOrderRequest;
import com.campus.groupbuy.dto.OrderQuery;
import com.campus.groupbuy.service.OrderService;
import com.campus.groupbuy.vo.OrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "03 团购订单")
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @Operation(summary = "参团下单（限流 + 预扣 + CAS + 一人一单；登录用户均可参团）")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody CreateOrderRequest request) {
        return Result.ok(orderService.create(request));
    }

    @Operation(summary = "我的订单分页")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    @GetMapping
    public Result<PageResult<OrderVO>> page(OrderQuery query) {
        return Result.ok(orderService.pageMine(query));
    }

    @Operation(summary = "订单详情（仅本人）")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    @GetMapping("/{id}")
    public Result<OrderVO> detail(@PathVariable Long id) {
        return Result.ok(orderService.detail(id));
    }

    @Operation(summary = "取消未支付订单（仅本人）")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id);
        return Result.ok();
    }
}
