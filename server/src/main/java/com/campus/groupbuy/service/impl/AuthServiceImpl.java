package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.LoginRequest;
import com.campus.groupbuy.dto.RegisterRequest;
import com.campus.groupbuy.entity.SysUser;
import com.campus.groupbuy.mapper.SysUserMapper;
import com.campus.groupbuy.security.JwtUtils;
import com.campus.groupbuy.service.AuthService;
import com.campus.groupbuy.vo.LoginVO;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String DEFAULT_ROLE = "RESIDENT";
    private static final List<String> ALLOWED_REGISTER_ROLES = List.of("RESIDENT", "LEADER");

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long register(RegisterRequest request) {
        if (sysUserMapper.selectByUsername(request.getUsername()) != null) {
            throw new BizException(ResultCode.DUPLICATE, "用户名已存在");
        }
        String roleCode = request.getRoleCode() == null || request.getRoleCode().isBlank()
                ? DEFAULT_ROLE : request.getRoleCode().toUpperCase();
        if (!ALLOWED_REGISTER_ROLES.contains(roleCode)) {
            throw new BizException(ResultCode.PARAM_ERROR, "只允许注册为 RESIDENT 或 LEADER");
        }
        Long roleId = sysUserMapper.selectRoleId(roleCode);
        if (roleId == null) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "角色初始化数据缺失：" + roleCode);
        }
        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone());
        user.setRealName(request.getRealName());
        user.setStatus(1);
        sysUserMapper.insert(user);
        sysUserMapper.insertUserRole(user.getId(), roleId);
        log.info("用户注册成功 userId={} username={} role={}", user.getId(), user.getUsername(), roleCode);
        return user.getId();
    }

    @Override
    public LoginVO login(LoginRequest request) {
        SysUser user = sysUserMapper.selectByUsername(request.getUsername());
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BizException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ResultCode.FORBIDDEN, "账号已被禁用");
        }
        List<String> roles = sysUserMapper.selectRoleCodes(user.getId());
        log.info("用户登录成功 userId={} username={}", user.getId(), user.getUsername());
        return new LoginVO(user.getId(), user.getUsername(),
                jwtUtils.createAccessToken(user.getId(), user.getUsername(), roles),
                jwtUtils.createRefreshToken(user.getId(), user.getUsername(), roles),
                roles);
    }

    @Override
    public LoginVO refresh(String refreshToken) {
        Claims claims;
        try {
            claims = jwtUtils.parse(refreshToken);
        } catch (Exception e) {
            throw new BizException(ResultCode.UNAUTHORIZED, "刷新令牌无效或已过期");
        }
        if (!"refresh".equals(claims.get("type", String.class))) {
            throw new BizException(ResultCode.UNAUTHORIZED, "令牌类型错误");
        }
        Long userId = Long.valueOf(claims.getSubject());
        String username = claims.get("username", String.class);
        List<String> roles = sysUserMapper.selectRoleCodes(userId);
        return new LoginVO(userId, username,
                jwtUtils.createAccessToken(userId, username, roles),
                jwtUtils.createRefreshToken(userId, username, roles),
                roles);
    }
}
