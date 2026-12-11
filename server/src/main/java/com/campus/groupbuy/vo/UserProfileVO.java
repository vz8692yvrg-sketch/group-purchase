package com.campus.groupbuy.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 个人中心：当前登录人的资料
 */
@Data
public class UserProfileVO {

    private Long userId;
    private String username;
    private String realName;
    private String phone;
    private String avatar;
    private List<String> roles;
    private LocalDateTime createdAt;
}
