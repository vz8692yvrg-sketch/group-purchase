package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.CommissionRateRequest;
import com.campus.groupbuy.dto.PickupPointUpdateRequest;
import com.campus.groupbuy.service.PickupPointService;
import com.campus.groupbuy.vo.PickupPointVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 自提点管理边界：
 * - 团长：查看 / 修改自己自提点的名称与地址（佣金比例、营业状态只读）
 * - 管理员：查看全部自提点、设置佣金比例、启用 / 停用
 */
@Tag(name = "12 自提点管理")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PickupPointController {

    private final PickupPointService pickupPointService;

    @Operation(summary = "团长：我的自提点")
    @PreAuthorize("hasRole('LEADER')")
    @GetMapping("/leader/pickup-point")
    public Result<PickupPointVO> myPoint() {
        return Result.ok(pickupPointService.myPoint());
    }

    @Operation(summary = "团长：修改我的自提点名称与地址")
    @PreAuthorize("hasRole('LEADER')")
    @PutMapping("/leader/pickup-point")
    public Result<Void> updateMyPoint(@Valid @RequestBody PickupPointUpdateRequest request) {
        pickupPointService.updateMyPoint(request);
        return Result.ok();
    }

    @Operation(summary = "后台：全部自提点（含团长与佣金比例）")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/pickup-points")
    public Result<List<PickupPointVO>> listAll() {
        return Result.ok(pickupPointService.listAll());
    }

    @Operation(summary = "后台：设置自提点佣金比例（0~50%）")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/pickup-points/{id}/commission-rate")
    public Result<Void> changeRate(@PathVariable Long id, @Valid @RequestBody CommissionRateRequest request) {
        pickupPointService.changeCommissionRate(id, request);
        return Result.ok();
    }

    @Operation(summary = "后台：启用 / 停用自提点（停用后不能开新团）")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/admin/pickup-points/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        pickupPointService.changeStatus(id, status);
        return Result.ok();
    }
}