package com.campus.groupbuy.entity;

import java.time.LocalDateTime;
import lombok.Data;

/**
 * 公告表：平台运营在后台发布，首页与活动列表展示
 */
@Data
public class Notice {

    private Long id;
    private String title;
    private String content;
    private Integer topFlag;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
