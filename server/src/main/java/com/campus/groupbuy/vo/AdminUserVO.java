package com.campus.groupbuy.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 后台用户管理视图（不含密码等敏感字段）
 */
@Data
public class AdminUserVO {

    private Long id;
    private String username;
    private String realName;
    private String phone;
    private String avatar;
    /** 1 正常 / 0 禁用 */
    private Integer status;
    private List<String> roles;
    private LocalDateTime createdAt;
}