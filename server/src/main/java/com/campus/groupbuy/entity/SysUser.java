package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;


/**
 * 用户表
 */
@Data
public class SysUser {

    private Long id;
    private String username;
    private String password;
    private String phone;
    private String realName;
    /** 头像地址：/uploads/xxx.png 或外链 */
    private String avatar;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
