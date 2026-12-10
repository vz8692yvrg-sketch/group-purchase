package com.campus.groupbuy.security;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 从 SecurityContext 取当前登录用户，避免在 Controller 里重复解析
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Long id)) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return id;
    }
}
