package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.PageQuery;
import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.service.AdminUserService;
import com.campus.groupbuy.vo.AdminUserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台用户管理：仅管理员；不能操作自己与其他管理员账号
 */
@Tag(name = "13 后台用户管理")
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @Operation(summary = "用户分页（按用户名 / 姓名 / 手机号搜索）")
    @GetMapping
    public Result<PageResult<AdminUserVO>> page(@RequestParam(required = false) String keyword,
                                                PageQuery page) {
        return Result.ok(adminUserService.page(keyword, page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "封禁 / 解封账号（禁用后无法登录与刷新令牌）")
    @PatchMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        adminUserService.changeStatus(id, status);
        return Result.ok();
    }
}