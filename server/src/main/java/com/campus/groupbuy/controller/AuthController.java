package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.LoginRequest;
import com.campus.groupbuy.dto.RefreshRequest;
import com.campus.groupbuy.dto.RegisterRequest;
import com.campus.groupbuy.entity.SysUser;
import com.campus.groupbuy.mapper.SysUserMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.AuthService;
import com.campus.groupbuy.vo.LoginVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "01 认证与用户")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SysUserMapper sysUserMapper;

    @Operation(summary = "注册")
    @PostMapping("/auth/register")
    public Result<Long> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(authService.register(request));
    }

    @Operation(summary = "登录")
    @PostMapping("/auth/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @Operation(summary = "刷新令牌")
    @PostMapping("/auth/refresh")
    public Result<LoginVO> refresh(@Valid @RequestBody RefreshRequest request) {
        return Result.ok(authService.refresh(request.getRefreshToken()));
    }

    @Operation(summary = "当前用户信息")
    @org.springframework.web.bind.annotation.GetMapping("/users/me")
    public Result<LoginVO> me() {
        Long userId = CurrentUser.id();
        SysUser user = sysUserMapper.selectById(userId);
        List<String> roles = sysUserMapper.selectRoleCodes(userId);
        LoginVO vo = new LoginVO(userId, user.getUsername(), null, null, roles);
        return Result.ok(vo);
    }
}
