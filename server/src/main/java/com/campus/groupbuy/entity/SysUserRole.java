package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;


/**
 * 用户角色关联表
 */
@Data
public class SysUserRole {

    private Long id;
    private Long userId;
    private Long roleId;
}
