package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.entity.SysUser;
import com.campus.groupbuy.mapper.SysUserMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.AdminUserService;
import com.campus.groupbuy.vo.AdminUserVO;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private final SysUserMapper sysUserMapper;

    @Override
    public PageResult<AdminUserVO> page(String keyword, int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<SysUser> users = sysUserMapper.pageUsers(keyword);
        PageInfo<SysUser> info = new PageInfo<>(users);
        List<AdminUserVO> list = info.getList().stream().map(this::toVo).toList();
        return PageResult.of(info.getTotal(), info.getPages(), list);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long userId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ResultCode.PARAM_ERROR, "状态只能为 0（禁用）或 1（正常）");
        }
        if (userId.equals(CurrentUser.id())) {
            throw new BizException(ResultCode.FORBIDDEN, "不能禁用自己的账号");
        }
        SysUser target = sysUserMapper.selectById(userId);
        if (target == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        if (sysUserMapper.selectRoleCodes(userId).contains("ADMIN")) {
            throw new BizException(ResultCode.FORBIDDEN, "不能操作管理员账号");
        }
        sysUserMapper.updateStatus(userId, status);
        log.info("管理员变更用户状态 targetUserId={} status={} operator={}", userId, status, CurrentUser.id());
    }

    private AdminUserVO toVo(SysUser user) {
        AdminUserVO vo = new AdminUserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setPhone(user.getPhone());
        vo.setAvatar(user.getAvatar());
        vo.setStatus(user.getStatus());
        vo.setRoles(sysUserMapper.selectRoleCodes(user.getId()));
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}