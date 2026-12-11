package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.PasswordChangeRequest;
import com.campus.groupbuy.dto.ProfileUpdateRequest;
import com.campus.groupbuy.entity.SysUser;
import com.campus.groupbuy.mapper.SysUserMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.vo.UserProfileVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 个人中心：查看与修改自己的资料、密码
 */
@Slf4j
@Tag(name = "01 认证与用户")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;

    @Operation(summary = "我的资料")
    @GetMapping("/profile")
    public Result<UserProfileVO> profile() {
        Long userId = CurrentUser.id();
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        UserProfileVO vo = new UserProfileVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setPhone(user.getPhone());
        vo.setAvatar(user.getAvatar());
        vo.setRoles(sysUserMapper.selectRoleCodes(userId));
        vo.setCreatedAt(user.getCreatedAt());
        return Result.ok(vo);
    }

    @Operation(summary = "修改我的资料（用户名 / 昵称 / 手机号 / 头像）")
    @PutMapping("/profile")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        Long userId = CurrentUser.id();
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        String username = request.getUsername().trim();
        SysUser sameName = sysUserMapper.selectByUsername(username);
        if (sameName != null && !sameName.getId().equals(userId)) {
            throw new BizException(ResultCode.DUPLICATE, "用户名已被占用");
        }
        String phone = request.getPhone() == null ? null : request.getPhone().trim();
        if (phone != null && phone.isEmpty()) {
            phone = null;
        }
        if (phone != null) {
            SysUser samePhone = sysUserMapper.selectByPhone(phone);
            if (samePhone != null && !samePhone.getId().equals(userId)) {
                throw new BizException(ResultCode.DUPLICATE, "手机号已被其他账号绑定");
            }
        }
        user.setUsername(username);
        user.setRealName(request.getRealName());
        user.setPhone(phone);
        user.setAvatar(request.getAvatar());
        sysUserMapper.updateProfile(user);
        log.info("用户修改资料 userId={} username={}", userId, username);
        return Result.ok();
    }

    @Operation(summary = "修改我的密码")
    @PutMapping("/password")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        Long userId = CurrentUser.id();
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BizException(ResultCode.PARAM_ERROR, "旧密码不正确");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new BizException(ResultCode.PARAM_ERROR, "新密码不能与旧密码相同");
        }
        sysUserMapper.updatePassword(userId, passwordEncoder.encode(request.getNewPassword()));
        log.info("用户修改密码 userId={}", userId);
        return Result.ok();
    }
}
