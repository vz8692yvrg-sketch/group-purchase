package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.ActivityCreateRequest;
import com.campus.groupbuy.dto.ActivityQuery;
import com.campus.groupbuy.service.ActivityService;
import com.campus.groupbuy.vo.ActivityVO;
import com.campus.groupbuy.vo.ParticipantVO;
import com.campus.groupbuy.vo.PickupPointOptionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "02 团购活动")
@RestController
@RequestMapping("/api/activities")
@RequiredArgsConstructor
@Validated
public class ActivityController {

    private final ActivityService activityService;

    @Operation(summary = "活动组合条件分页查询")
    @GetMapping
    public Result<PageResult<ActivityVO>> page(ActivityQuery query) {
        return Result.ok(activityService.page(query));
    }

    @Operation(summary = "有活动的自提点清单（居民端筛选用）")
    @GetMapping("/pickup-points")
    public Result<List<PickupPointOptionVO>> pointOptions() {
        return Result.ok(activityService.pointOptions());
    }

    @Operation(summary = "活动详情（走缓存）")
    @GetMapping("/{id}")
    public Result<ActivityVO> detail(@PathVariable Long id) {
        return Result.ok(activityService.detail(id));
    }

    @Operation(summary = "已参团成员（头像墙，昵称已脱敏）")
    @GetMapping("/{id}/participants")
    public Result<List<ParticipantVO>> participants(@PathVariable Long id,
                                                    @RequestParam(defaultValue = "6")
                                                    @Min(1) @Max(20) Integer limit) {
        return Result.ok(activityService.participants(id, limit));
    }

    @Operation(summary = "团长开团")
    @PreAuthorize("hasRole('LEADER')")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody ActivityCreateRequest request) {
        return Result.ok(activityService.create(request));
    }

    @Operation(summary = "活动状态变更（团长限本自提点，管理员可监管全平台；走状态机）")
    @PreAuthorize("hasAnyRole('LEADER','ADMIN')")
    @PatchMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id,
                                     @RequestParam @Min(0) @Max(3) Integer status) {
        activityService.changeStatus(id, status);
        return Result.ok();
    }
}
