package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.PageQuery;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.CouponForm;
import com.campus.groupbuy.service.CouponService;
import com.campus.groupbuy.vo.CouponVO;
import com.campus.groupbuy.vo.UserCouponVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "10 优惠券")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    @Operation(summary = "可领取的优惠券列表")
    @GetMapping("/coupons")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    public Result<List<CouponVO>> available() {
        return Result.ok(couponService.listAvailable());
    }

    @Operation(summary = "领取优惠券")
    @PostMapping("/coupons/{id}/receive")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    public Result<Void> receive(@PathVariable Long id) {
        couponService.receive(id);
        return Result.ok();
    }

    @Operation(summary = "我的优惠券")
    @GetMapping("/my-coupons")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    public Result<List<UserCouponVO>> mine(@RequestParam(required = false) Integer status) {
        return Result.ok(couponService.myCoupons(status));
    }

    @Operation(summary = "下单可用券（按订单金额筛选）")
    @GetMapping("/my-coupons/usable")
    @PreAuthorize("hasAnyRole('RESIDENT','LEADER','ADMIN')")
    public Result<List<UserCouponVO>> usable(@RequestParam BigDecimal amount) {
        return Result.ok(couponService.usable(amount));
    }

    @Operation(summary = "后台：优惠券分页")
    @GetMapping("/admin/coupons")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<CouponVO>> page(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) Integer status,
                                             PageQuery page) {
        return Result.ok(couponService.pageAdmin(keyword, status, page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "后台：新建优惠券")
    @PostMapping("/admin/coupons")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Long> create(@RequestBody CouponForm form) {
        return Result.ok(couponService.create(form));
    }

    @Operation(summary = "后台：编辑优惠券")
    @PutMapping("/admin/coupons/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> update(@PathVariable Long id, @RequestBody CouponForm form) {
        couponService.update(id, form);
        return Result.ok();
    }

    @Operation(summary = "后台：上下架优惠券")
    @PatchMapping("/admin/coupons/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        couponService.changeStatus(id, status);
        return Result.ok();
    }

    @Operation(summary = "后台：删除优惠券")
    @DeleteMapping("/admin/coupons/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        couponService.delete(id);
        return Result.ok();
    }
}
