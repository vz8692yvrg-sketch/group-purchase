package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.PaymentCallbackRequest;
import com.campus.groupbuy.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@Tag(name = "04 支付")
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @Operation(summary = "模拟支付回调（验签 + 幂等）")
    @PostMapping("/callback")
    public Result<Void> callback(@Valid @RequestBody PaymentCallbackRequest request) {
        paymentService.callback(request);
        return Result.ok();
    }

    @Operation(summary = "生成回调签名（仅演示用，登录用户且只能签自己的订单）")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    @GetMapping("/sign")
    public Result<String> sign(@RequestParam Long orderId,
                               @RequestParam String outTradeNo,
                               @RequestParam BigDecimal amount) {
        return Result.ok(paymentService.signForCurrentUser(orderId, outTradeNo, amount));
    }
}
