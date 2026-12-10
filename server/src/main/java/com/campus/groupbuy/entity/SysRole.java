package com.campus.groupbuy.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;


/**
 * 角色表
 */
@Data
public class SysRole {

    private Long id;
    private String roleCode;
    private String roleName;
}
