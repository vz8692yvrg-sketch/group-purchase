package com.campus.groupbuy.service;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.LoginRequest;
import com.campus.groupbuy.dto.RegisterRequest;
import com.campus.groupbuy.entity.SysUser;
import com.campus.groupbuy.mapper.SysUserMapper;
import com.campus.groupbuy.security.JwtUtils;
import com.campus.groupbuy.service.impl.AuthServiceImpl;
import com.campus.groupbuy.vo.LoginVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("认证服务")
class AuthServiceImplTest {

    @Mock private SysUserMapper sysUserMapper;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtUtils jwtUtils;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(sysUserMapper, passwordEncoder, jwtUtils);
    }

    @Test
    @DisplayName("登录成功返回双 Token 与角色")
    void loginSuccess() {
        SysUser user = new SysUser();
        user.setId(4L);
        user.setUsername("user03");
        user.setPassword("hash");
        user.setStatus(1);
        when(sysUserMapper.selectByUsername("user03")).thenReturn(user);
        when(passwordEncoder.matches("123456", "hash")).thenReturn(true);
        when(sysUserMapper.selectRoleCodes(4L)).thenReturn(List.of("RESIDENT"));
        when(jwtUtils.createAccessToken(anyLong(), anyString(), any())).thenReturn("access-token");
        when(jwtUtils.createRefreshToken(anyLong(), anyString(), any())).thenReturn("refresh-token");

        LoginRequest req = new LoginRequest();
        req.setUsername("user03");
        req.setPassword("123456");
        LoginVO vo = authService.login(req);
        assertEquals("access-token", vo.getAccessToken());
        assertEquals(1, vo.getRoles().size());
    }

    @Test
    @DisplayName("用户不存在返回 40101")
    void loginUserNotFound() {
        when(sysUserMapper.selectByUsername("ghost")).thenReturn(null);
        LoginRequest req = new LoginRequest();
        req.setUsername("ghost");
        req.setPassword("123456");
        BizException e = assertThrows(BizException.class, () -> authService.login(req));
        assertEquals(ResultCode.UNAUTHORIZED.getCode(), e.getCode());
    }

    @Test
    @DisplayName("密码错误返回 40101")
    void loginWrongPassword() {
        SysUser user = new SysUser();
        user.setId(4L);
        user.setPassword("hash");
        user.setStatus(1);
        when(sysUserMapper.selectByUsername("user03")).thenReturn(user);
        when(passwordEncoder.matches("bad", "hash")).thenReturn(false);
        LoginRequest req = new LoginRequest();
        req.setUsername("user03");
        req.setPassword("bad");
        BizException e = assertThrows(BizException.class, () -> authService.login(req));
        assertEquals(ResultCode.UNAUTHORIZED.getCode(), e.getCode());
    }

    @Test
    @DisplayName("账号被禁用返回 40301")
    void loginDisabled() {
        SysUser user = new SysUser();
        user.setId(4L);
        user.setPassword("hash");
        user.setStatus(0);
        when(sysUserMapper.selectByUsername("user03")).thenReturn(user);
        when(passwordEncoder.matches("123456", "hash")).thenReturn(true);
        LoginRequest req = new LoginRequest();
        req.setUsername("user03");
        req.setPassword("123456");
        BizException e = assertThrows(BizException.class, () -> authService.login(req));
        assertEquals(ResultCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("注册：用户名重复被拒")
    void registerDuplicate() {
        when(sysUserMapper.selectByUsername("user03")).thenReturn(new SysUser());
        RegisterRequest req = new RegisterRequest();
        req.setUsername("user03");
        req.setPassword("123456");
        BizException e = assertThrows(BizException.class, () -> authService.register(req));
        assertEquals(ResultCode.DUPLICATE.getCode(), e.getCode());
    }

    @Test
    @DisplayName("注册：不允许注册管理员角色")
    void registerAdminRejected() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("newbie");
        req.setPassword("123456");
        req.setRoleCode("ADMIN");
        BizException e = assertThrows(BizException.class, () -> authService.register(req));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
    }

    @Test
    @DisplayName("注册成功写入用户与角色关联")
    void registerSuccess() {
        when(sysUserMapper.selectByUsername("newbie")).thenReturn(null);
        when(sysUserMapper.selectRoleId("RESIDENT")).thenReturn(1L);
        when(passwordEncoder.encode("123456")).thenReturn("hash");
        when(sysUserMapper.insert(any(SysUser.class))).thenAnswer(inv -> {
            SysUser u = inv.getArgument(0);
            u.setId(88L);
            return 1;
        });

        RegisterRequest req = new RegisterRequest();
        req.setUsername("newbie");
        req.setPassword("123456");
        Long id = authService.register(req);
        assertEquals(88L, id);
        verify(sysUserMapper).insertUserRole(88L, 1L);
    }

    @Test
    @DisplayName("刷新令牌无效")
    void refreshInvalid() {
        when(jwtUtils.parse("bad")).thenThrow(new RuntimeException("expired"));
        BizException e = assertThrows(BizException.class, () -> authService.refresh("bad"));
        assertEquals(ResultCode.UNAUTHORIZED.getCode(), e.getCode());
    }
}
