package com.campus.groupbuy.service;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.vo.AdminUserVO;

/**
 * 后台用户管理：仅管理员可用
 */
public interface AdminUserService {

    PageResult<AdminUserVO> page(String keyword, int pageNum, int pageSize);

    /** 封禁 / 解封账号；不能操作自己，也不能操作管理员账号 */
    void changeStatus(Long userId, Integer status);
}